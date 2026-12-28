package com.chemiera.chera.sync;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.zip.CRC32C;
import org.junit.jupiter.api.Test;

final class ProcessWireTest {
    private static final int HEADER = 24;
    private static final String NOTE = "保留母液和尾矿，检查副产物输出容量。".repeat(55);
    private static final String FORMULA = "N₂ + 3H₂ ⇌ 2NH₃ · ".repeat(24);

    private static Process process(String id, String note, String equation) {
        return new Process(
                id,
                "catalytic_pool",
                List.of(new Part("chera:plant_ash", 4, 10000)),
                List.of(new Part("minecraft:water", 8000, 10000)),
                List.of(
                        new Part("sample:trace", 1, 10000, 1, 1250),
                        new Part("sample:ore", 3, 150)),
                List.of(new Part("sample:filtrate", 575, 10000)),
                "sample:promoter",
                1_000_000,
                1_000_000,
                3,
                2,
                "mineral",
                equation,
                note,
                true);
    }

    private static List<Process> rows(int count, String note, String equation) {
        return IntStream.range(0, count)
                .mapToObj(n -> process("sample:deposits/line_" + n, note, equation))
                .toList();
    }

    private static List<Process> roundTrip(List<Process> source) {
        var frames = ProcessWire.frames(31, source);
        var receiver = new ProcessWire.Receiver();
        List<Process> result = null;
        for (var frame : frames) {
            assertTrue(frame.length <= ProcessWire.MAX_FRAME);
            assertNull(result, "published before the last fragment");
            result = receiver.accept(frame);
        }
        assertNotNull(result);
        return result;
    }

    @Test
    void bundledAndExternalProcessesPreserveEveryFieldInOrder() {
        var source = new ArrayList<>(Catalog.builtins());
        source.add(process("extra:" + "a".repeat(154), "测".repeat(1024), "氧".repeat(512)));
        source.add(process("example:demo/ion-1", "🧪 产物\n第二行", FORMULA));
        var result = roundTrip(source);
        assertEquals(source, result);
        assertThrows(UnsupportedOperationException.class, () -> result.remove(0));
        assertEquals(List.of(), roundTrip(List.of()));
        var full = rows(ProcessWire.MAX_PROCESSES, "", "");
        assertEquals(full, roundTrip(full));
    }

    @Test
    void fragmentsCanArriveBackwardsAndBeRepeatedButCommitOnce() {
        var source = rows(35, NOTE, FORMULA);
        var frames = new ArrayList<>(ProcessWire.frames(58, source));
        assertTrue(frames.size() > 3);
        Collections.reverse(frames);
        var receiver = new ProcessWire.Receiver();
        for (int i = 0; i < frames.size() - 1; ++i) {
            assertNull(receiver.accept(frames.get(i)));
            assertNull(receiver.accept(frames.get(i).clone()));
        }
        assertEquals(source, receiver.accept(frames.get(frames.size() - 1)));
        for (var frame : frames) assertNull(receiver.accept(frame));
        receiver.reset();
        assertEquals(List.of(), receiver.accept(ProcessWire.frames(1, List.of()).get(0)));
    }

    @Test
    void staleFramesCannotReopenACompletedTransfer() {
        var first = rows(27, NOTE, FORMULA);
        var last = rows(16, "更新 · " + NOTE, FORMULA);
        var old = ProcessWire.frames(9, first);
        var next = ProcessWire.frames(10, last);
        var receiver = new ProcessWire.Receiver();
        assertNull(receiver.accept(old.get(0)));
        assertNull(receiver.accept(next.get(1)));
        for (var frame : old) assertNull(receiver.accept(frame));
        List<Process> finalResult = null;
        for (int i = 0; i < next.size(); i++) {
            if (i == 1) continue;
            assertNull(finalResult);
            finalResult = receiver.accept(next.get(i));
        }
        assertEquals(last, finalResult);
        for (var frame : old) assertNull(receiver.accept(frame));
    }

    @Test
    void invalidOrAmbiguousPacketsNeverProduceAReplacement() {
        var frames = ProcessWire.frames(8, rows(32, NOTE, FORMULA));
        var receiver = new ProcessWire.Receiver();
        byte[] head = frames.get(0);
        assertNull(receiver.accept(head));
        byte[] conflicting = head.clone();
        conflicting[HEADER + 3] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> receiver.accept(conflicting));
        for (var frame : frames) assertNull(receiver.accept(frame));
        receiver.reset();
        assertNull(receiver.accept(head));
        byte[] other = frames.get(1).clone();
        other[16] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> receiver.accept(other));
        for (int n : new int[] {0, 1, HEADER, ProcessWire.MAX_FRAME + 1}) {
            assertThrows(IllegalArgumentException.class, () -> receiver.accept(new byte[n]));
        }
        for (Consumer<ByteBuffer> bad :
                List.<Consumer<ByteBuffer>>of(
                        buf -> buf.putInt(0, 0),
                        buf -> buf.putLong(4, 0),
                        buf -> buf.putLong(4, -1),
                        buf -> buf.putInt(12, 0),
                        buf -> buf.putInt(12, ProcessWire.MAX_BYTES + 1),
                        buf -> buf.putShort(20, (short) -1),
                        buf -> buf.putShort(22, (short) 0))) {
            byte[] invalid = head.clone();
            bad.accept(ByteBuffer.wrap(invalid));
            assertThrows(IllegalArgumentException.class, () -> receiver.accept(invalid));
        }
        byte[] one = ProcessWire.frames(9, rows(1, "", "")).get(0);
        one[one.length - 1] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> receiver.accept(one));
    }

    private static void rejectWithValidChecksum(byte[] frame) {
        var crc = new CRC32C();
        crc.update(frame, HEADER, frame.length - HEADER);
        ByteBuffer.wrap(frame).putInt(12, frame.length - HEADER).putInt(16, (int) crc.getValue());
        assertThrows(
                IllegalArgumentException.class, () -> new ProcessWire.Receiver().accept(frame));
    }

    @Test
    void decodedContentsAreCheckedEvenWhenTheChecksumMatches() {
        var row = rows(1, "测试", FORMULA).get(0);
        byte[] frame = ProcessWire.frames(1, List.of(row)).get(0);
        int inputs = HEADER + 6 + row.id().length() + row.machine().length();
        int amount = inputs + 3 + row.itemsIn().get(0).id().length();
        rejectWithValidChecksum(Arrays.copyOf(frame, frame.length + 1));
        rejectWithValidChecksum(Arrays.copyOf(frame, frame.length - 1));
        for (Consumer<ByteBuffer> bad :
                List.<Consumer<ByteBuffer>>of(
                        buf -> buf.putShort(HEADER, (short) 2049),
                        buf -> buf.putShort(HEADER + 2, (short) 65535),
                        buf -> buf.put(HEADER + 4, (byte) 0xff),
                        buf -> buf.put(HEADER + 4, (byte) '!'),
                        buf -> buf.put(inputs, (byte) 7),
                        buf -> buf.putShort(amount, (short) 65),
                        buf -> buf.putShort(amount + 2, (short) 10_001),
                        buf -> buf.put(frame.length - 1, (byte) 2))) {
            byte[] invalid = frame.clone();
            bad.accept(ByteBuffer.wrap(invalid));
            rejectWithValidChecksum(invalid);
        }
        byte[] dup = ProcessWire.frames(1, rows(2, "x", "")).get(0);
        int rowBytes = (dup.length - HEADER - 2) / 2;
        System.arraycopy(dup, HEADER + 2, dup, HEADER + 2 + rowBytes, rowBytes);
        rejectWithValidChecksum(dup);
    }

    @Test
    void preflightBoundsEachFieldAndTheTotalPayload() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ProcessWire.validate(Collections.nCopies(2049, process("test:a", "", ""))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ProcessWire.validate(
                                List.of(process("demo:x", "", ""), process("demo:x", "", ""))));
        for (var row :
                List.of(
                        process("demo:" + "x".repeat(156), "", ""),
                        process("demo:one", "界".repeat(1025), ""),
                        process("demo:two", "", "N".repeat(513)),
                        process("demo:broken", String.valueOf((char) 0xd800), ""))) {
            assertThrows(IllegalArgumentException.class, () -> ProcessWire.validate(List.of(row)));
        }
        var excessive = rows(2048, "样".repeat(1024), "氨".repeat(512));
        var error =
                assertThrows(IllegalArgumentException.class, () -> ProcessWire.validate(excessive));
        assertTrue(error.getMessage().contains("8 MiB"), error.getMessage());
    }

    @Test
    void switchingServersCleansPartialAndPublishedStateWithoutTouchingAnIntegratedWorld() {
        var session = new ProcessSession();
        var local = Catalog.processes();
        var a = new Object();
        var b = new Object();
        var table = rows(30, NOTE, FORMULA);
        var frames = ProcessWire.frames(8, table);
        try {
            session.login(a, false);
            session.accept(a, frames.get(0));
            assertSame(local, Catalog.processes());
            session.logout(a);
            session.login(b, false);
            for (var frame : frames) session.accept(a, frame);
            assertSame(local, Catalog.processes());
            for (var frame : frames) session.accept(b, frame);
            assertEquals(table, Catalog.processes());
            session.logout(a);
            assertEquals(table, Catalog.processes());
            var corrupted = ProcessWire.frames(9, List.of()).get(0);
            corrupted[corrupted.length - 1] ^= 1;
            assertThrows(IllegalArgumentException.class, () -> session.accept(b, corrupted));
            assertEquals(table, Catalog.processes());
            session.login(a, true);
            for (var frame : frames) session.accept(a, frame);
            assertSame(local, Catalog.processes());
            session.login(b, false);
            session.accept(b, ProcessWire.frames(1, List.of()).get(0));
            assertTrue(Catalog.processes().isEmpty());
            session.logout(null);
            assertSame(local, Catalog.processes());
        } finally {
            session.logout(null);
            Catalog.clearRemote();
        }
    }

    @Test
    void maximumCatalogUsesFullFramesAndRejectsOneExtraByte() {
        var source = new ArrayList<>(rows(ProcessWire.MAX_PROCESSES, "", ""));
        int overhead = ByteBuffer.wrap(ProcessWire.frames(1, source).get(0)).getInt(12);
        int left = ProcessWire.MAX_BYTES - overhead;
        for (int i = 0; i < source.size(); i++) {
            int bytes = left / (source.size() - i);
            left -= bytes;
            int noteBytes = bytes - 3 * 512;
            String note = "液".repeat(noteBytes / 3) + ".".repeat(noteBytes % 3);
            source.set(i, process(source.get(i).id(), note, "氨".repeat(512)));
        }

        ProcessWire.validate(source);
        var frames = ProcessWire.frames(1, source);
        assertEquals(ProcessWire.MAX_BYTES, ByteBuffer.wrap(frames.get(0)).getInt(12));
        int transferred = 0;
        var receiver = new ProcessWire.Receiver();
        for (int i = 0; i < frames.size(); i++) {
            var frame = frames.get(i);
            transferred += frame.length - HEADER;
            var result = receiver.accept(frame);
            if (i + 1 < frames.size()) {
                assertNull(result);
                assertEquals(ProcessWire.MAX_FRAME, frame.length);
            } else {
                assertEquals(source, result);
            }
        }
        assertEquals(ProcessWire.MAX_BYTES, transferred);
        var row = source.get(0);
        source.set(0, process(row.id(), row.note() + ".", row.equation()));
        assertThrows(IllegalArgumentException.class, () -> ProcessWire.validate(source));
        assertThrows(IllegalArgumentException.class, () -> ProcessWire.frames(2, source));
    }

    @Test
    void stoppedServersAndReplacedPlayersCannotReceiveQueuedBroadcasts() {
        record Player(String name, boolean connected, List<byte[]> inbox) {
            Player(String name, boolean connected) {
                this(name, connected, new ArrayList<>());
            }

            long serial() {
                return ByteBuffer.wrap(inbox.get(inbox.size() - 1)).getLong(4);
            }
        }
        var server = new String("server");
        var next = new String("server");
        var oldPlayer = new Player("A", true);
        var replacement = new Player("A", true);
        var observer = new Player("B", true);
        var disconnected = new Player("C", false);
        var publisher =
                new ProcessPublisher<Object, Player>(
                        Player::connected, (player, frame) -> player.inbox().add(frame));
        publisher.send(server, List.of(oldPlayer));
        assertTrue(oldPlayer.inbox().isEmpty());
        publisher.started(server);
        publisher.send(server, List.of(oldPlayer));
        int count = oldPlayer.inbox().size();
        assertTrue(count >= 1);
        assertEquals(1, oldPlayer.serial());

        // A fresh list is supplied at dispatch time. Neither a UUID nor a name is a connection.
        publisher.started(server);
        publisher.send(server, List.of(replacement, observer, disconnected));
        assertEquals(count, oldPlayer.inbox().size());
        assertEquals(count, replacement.inbox().size());
        assertEquals(2, replacement.serial());
        assertSame(replacement.inbox().get(0), observer.inbox().get(0));
        assertTrue(disconnected.inbox().isEmpty());

        Runnable queued = () -> publisher.send(server, List.of(replacement));
        publisher.stopped(server);
        assertNull(publisher.current());
        queued.run();
        publisher.started(next);
        publisher.stopped(server);
        queued.run();
        assertSame(next, publisher.current());
        assertEquals(count, replacement.inbox().size());
        publisher.send(next, List.of(observer));
        assertEquals(1, observer.serial());
        assertEquals(count * 2, observer.inbox().size());
    }

    @Test
    void sameServerRejoinsAndLateEventsAreScopedByConnectionIdentity() {
        var session = new ProcessSession();
        var local = Catalog.processes();
        var old = new String("example:25565");
        var next = new String("example:25565");
        var a = rows(33, NOTE, FORMULA);
        var frames = ProcessWire.frames(11, a);
        try {
            session.login(old, false);
            session.accept(old, frames.get(0));
            session.login(old, false);
            for (int i = 1; i < frames.size(); i++) session.accept(old, frames.get(i));
            assertEquals(a, Catalog.processes());
            session.logout(old);
            for (var frame : ProcessWire.frames(12, List.of())) session.accept(old, frame);
            assertSame(local, Catalog.processes());
            session.login(next, false);
            var b = rows(3, "重新登录", "");
            for (var frame : ProcessWire.frames(1, b)) session.accept(next, frame);
            session.logout(old);
            for (var frame : frames) session.accept(old, frame);
            assertEquals(b, Catalog.processes());
            session.logout(next);
            assertSame(local, Catalog.processes());
        } finally {
            session.logout(null);
            Catalog.clearRemote();
        }
    }

    @Test
    void localProviderConflictsCannotReplaceARemoteSnapshotOrEraseValidLocalChanges() {
        var session = new ProcessSession();
        var connection = new Object();
        var remote = process("wirecase:mix", "远程规则", FORMULA);
        var local = process("wirecase:mix", "本地规则", FORMULA);
        try {
            session.login(connection, false);
            session.accept(connection, ProcessWire.frames(1, List.of(remote)).get(0));
            ChemieraApi.configure("wirecase", batch -> batch.add(local));
            assertEquals(List.of(remote), Catalog.processes());
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            ChemieraApi.configure(
                                    "wirecase",
                                    batch -> {
                                        batch.add(remote);
                                        batch.add(local);
                                    }));
            assertEquals(remote, Catalog.process("wirecase:mix"));
            session.logout(connection);
            assertEquals(local, Catalog.process("wirecase:mix"));
        } finally {
            session.logout(null);
            Catalog.clearRemote();
            ChemieraApi.configure("wirecase", batch -> {});
        }
    }

    @Test
    void aNewJavaBroadcastDuringAnOldOneCannotMixBatchesAcrossRecipients() {
        class Player {
            final ProcessWire.Receiver receiver = new ProcessWire.Receiver();
            final List<List<Process>> updates = new ArrayList<>();
            Runnable onFirstFrame;

            void accept(byte[] frame) {
                var complete = receiver.accept(frame);
                if (complete != null) updates.add(complete);
                Runnable action = onFirstFrame;
                onFirstFrame = null;
                if (action != null) action.run();
            }
        }

        var first = new Player();
        var second = new Player();
        var players = List.of(first, second);
        var publisher = new ProcessPublisher<Object, Player>(player -> true, Player::accept);
        var server = new Object();
        publisher.started(server);
        try {
            assertTrue(ProcessWire.frames(1, Catalog.processes()).size() > 1);
            first.onFirstFrame =
                    () -> {
                        ChemieraApi.configure(
                                "wirecase",
                                batch -> batch.add(process("wirecase:mix", "新工艺", FORMULA)));
                        publisher.send(server, players);
                    };
            publisher.send(server, players);
            assertNotNull(Catalog.process("wirecase:mix"));
            assertEquals(List.of(Catalog.processes()), first.updates);
            assertEquals(first.updates, second.updates);
        } finally {
            publisher.stopped(server);
            ChemieraApi.configure("wirecase", batch -> {});
        }
    }
}
