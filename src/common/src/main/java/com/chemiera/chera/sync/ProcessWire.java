package com.chemiera.chera.sync;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32C;

/**
 * Versioned, ordered Chemiera processes. A message is a complete replacement, including an empty
 * catalog. The uncompressed byte limit applies before fragmentation on all loaders.
 */
public final class ProcessWire {
    /** Includes built-ins, external registrations and active datapack processes. */
    public static final int MAX_PROCESSES = 2048;

    /** Upper bound for one complete catalog, excluding frame headers. */
    public static final int MAX_BYTES = 8 * 1024 * 1024;

    /** Below the smallest loader's single-message threshold, including our fixed header. */
    public static final int MAX_FRAME = 24 * 1024;

    /** Required by the versioned recipe browser and its matching client projection. */
    public static final String VERSION = "3";

    private static final int MAGIC = 0x43485003; // CHP, protocol 3
    private static final int HEADER = Integer.BYTES * 3 + Long.BYTES + Short.BYTES * 2;
    private static final int CHUNK = MAX_FRAME - HEADER;
    private static final int ID = 160, NAME = 40, EQUATION = 512, NOTE = 1024;

    private ProcessWire() {}

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException("Chemiera process sync: " + message);
    }

    /** Checks the complete encoded size and format before a server publishes a changed table. */
    public static void validate(List<Process> recipes) {
        encode(recipes, OutputStream.nullOutputStream());
    }

    /** Encodes one immutable snapshot for all recipients. Serial numbers increase per server. */
    public static List<byte[]> frames(long serial, List<Process> recipes) {
        require(serial > 0, "invalid sequence");
        var bytes = new ByteArrayOutputStream(4096);
        encode(recipes, bytes);
        byte[] data = bytes.toByteArray();
        int checksum = checksum(data);
        int count = parts(data.length);
        var frames = new ArrayList<byte[]>(count);
        for (int i = 0; i < count; i++) {
            int offset = i * CHUNK;
            int length = Math.min(CHUNK, data.length - offset);
            frames.add(
                    ByteBuffer.allocate(HEADER + length)
                            .putInt(MAGIC)
                            .putLong(serial)
                            .putInt(data.length)
                            .putInt(checksum)
                            .putShort((short) i)
                            .putShort((short) count)
                            .put(data, offset, length)
                            .array());
        }
        return List.copyOf(frames);
    }

    private static int parts(int bytes) {
        return (bytes + CHUNK - 1) / CHUNK;
    }

    private static int checksum(byte[] data) {
        var crc = new CRC32C();
        crc.update(data, 0, data.length);
        return (int) crc.getValue();
    }

    private static void validateRow(Process row, HashSet<String> keys) {
        require(row != null && row.id() != null && keys.add(row.id()), "missing or duplicate ID");
        ChemieraApi.validate(row);
    }

    private static void encode(List<Process> recipes, OutputStream destination) {
        require(recipes != null && recipes.size() <= MAX_PROCESSES, "too many processes");
        var keys = new HashSet<String>();
        var writer = new Writer(destination);
        try {
            writer.out.writeShort(recipes.size());
            for (var row : recipes) {
                validateRow(row, keys);
                writer.row(row);
            }
            var definitions = Gameplay.current().definitions();
            if (!definitions.isEmpty()) writer.rules(definitions);
        } catch (IOException error) {
            throw new IllegalArgumentException("Invalid Chemiera catalog encoding", error);
        }
    }

    private record Decoded(List<Process> recipes, Gameplay.State rules) {}

    private static Decoded decode(byte[] data) {
        try {
            var reader = new Reader(new DataInputStream(new ByteArrayInputStream(data)));
            int count = reader.in.readUnsignedShort();
            require(count <= MAX_PROCESSES, "too many processes");
            var keys = new HashSet<String>();
            var rows = new ArrayList<Process>(count);
            for (int i = 0; i < count; i++) {
                Process row = reader.row();
                rows.add(row);
            }
            var state = Gameplay.decode(reader.in.available() == 0 ? Map.of() : reader.rules());
            require(reader.in.read() == -1, "trailing catalog bytes");
            Gameplay.checking(
                    state,
                    () -> {
                        for (var row : rows) validateRow(row, keys);
                        return null;
                    });
            return new Decoded(List.copyOf(rows), state);
        } catch (IOException error) {
            throw new IllegalArgumentException("Malformed Chemiera catalog", error);
        }
    }

    private static final class Writer {
        private final CharsetEncoder encoder = StandardCharsets.UTF_8.newEncoder();
        private final ByteBuffer scratch = ByteBuffer.allocate(4 * NOTE);
        private final DataOutputStream out;

        private Writer(OutputStream destination) {
            out = new DataOutputStream(destination);
        }

        private void reserve(int size) {
            require(out.size() + size <= MAX_BYTES, "catalog exceeds 8 MiB");
        }

        private void text(String value, int limit) throws IOException {
            require(
                    value != null
                            && value.length() <= limit * 2
                            && value.codePointCount(0, value.length()) <= limit,
                    "field too long");
            scratch.clear();
            var result = encoder.reset().encode(CharBuffer.wrap(value), scratch, true);
            require(result.isUnderflow() && encoder.flush(scratch).isUnderflow(), "invalid UTF-8");
            int length = scratch.position();
            reserve(Short.BYTES + length);
            out.writeShort(length);
            out.write(scratch.array(), 0, length);
        }

        private void lanes(List<Part> lane, int limit) throws IOException {
            require(lane.size() <= limit, "too many process lanes");
            reserve(1);
            out.writeByte(lane.size());
            for (var part : lane) {
                text(part.id(), ID);
                reserve(3 * Short.BYTES + 1);
                out.writeShort(part.amount());
                out.writeShort(part.chance());
                out.writeByte(part.bonus());
                out.writeShort(part.bonusChance());
            }
        }

        private void rules(Map<String, Map<String, String>> data) throws IOException {
            reserve(Short.BYTES);
            out.writeShort(data.size());
            for (var rule : data.entrySet()) {
                text(rule.getKey(), ID + 16);
                reserve(1);
                out.writeByte(rule.getValue().size());
                for (var field : new TreeMap<>(rule.getValue()).entrySet()) {
                    text(field.getKey(), 48);
                    text(field.getValue(), 512);
                }
            }
        }

        private void row(Process row) throws IOException {
            text(row.id(), ID);
            text(row.machine(), ID);
            lanes(row.itemsIn(), 6);
            lanes(row.fluidsIn(), 4);
            lanes(row.itemsOut(), 6);
            lanes(row.fluidsOut(), 4);
            text(row.catalyst(), ID);
            reserve(2 * Integer.BYTES + 2);
            out.writeInt(row.ticks());
            out.writeInt(row.fe());
            out.writeByte(row.heat());
            out.writeByte(row.pressure());
            text(row.group(), NAME);
            text(row.equation(), EQUATION);
            text(row.note(), NOTE);
            reserve(1);
            out.writeBoolean(row.eco());
        }
    }

    private static final class Reader {
        private final CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();
        private final DataInputStream in;

        private Reader(DataInputStream in) {
            this.in = in;
        }

        private String text(int limit) throws IOException {
            int length = in.readUnsignedShort();
            require(length <= 4 * limit && length <= in.available(), "invalid UTF-8 length");
            String value = decoder.decode(ByteBuffer.wrap(in.readNBytes(length))).toString();
            require(value.codePointCount(0, value.length()) <= limit, "field too long");
            return value;
        }

        private List<Part> lanes(int limit) throws IOException {
            int count = in.readUnsignedByte();
            require(count <= limit, "too many process lanes");
            var lane = new ArrayList<Part>(count);
            for (int i = 0; i < count; i++)
                lane.add(
                        new Part(
                                text(ID),
                                in.readUnsignedShort(),
                                in.readUnsignedShort(),
                                in.readUnsignedByte(),
                                in.readUnsignedShort()));
            return lane;
        }

        private Map<String, Map<String, String>> rules() throws IOException {
            int count = in.readUnsignedShort();
            require(count > 0 && count <= Gameplay.MAX_RULES, "invalid rule count");
            Map<String, Map<String, String>> data = new TreeMap<>();
            for (int index = 0; index < count; index++) {
                String name = text(ID + 16);
                int size = in.readUnsignedByte();
                require(size <= 48, "invalid field count");
                Map<String, String> fields = new TreeMap<>();
                for (int n = 0; n < size; n++)
                    require(fields.putIfAbsent(text(48), text(512)) == null, "duplicate field");
                require(data.putIfAbsent(name, fields) == null, "duplicate rule");
            }
            return data;
        }

        private Process row() throws IOException {
            return new Process(
                    text(ID),
                    text(ID),
                    lanes(6),
                    lanes(4),
                    lanes(6),
                    lanes(4),
                    text(ID),
                    in.readInt(),
                    in.readInt(),
                    in.readUnsignedByte(),
                    in.readUnsignedByte(),
                    text(NAME),
                    text(EQUATION),
                    text(NOTE),
                    optional());
        }

        private boolean optional() throws IOException {
            int flag = in.readUnsignedByte();
            require(flag <= 1, "unsupported flags");
            return flag == 1;
        }
    }

    /**
     * One receiver per connection. It owns at most one unfinished catalog, storing only bytes
     * already received. Stale fragments cannot replace a newer snapshot or complete a previous one.
     */
    public static final class Receiver {
        private long sequence;
        private Gameplay.State rules = Gameplay.decode(Map.of());

        /** Matching rule set for the last complete return value of accept. */
        public Gameplay.State rules() {
            return rules;
        }

        private int expectedBytes, expectedChecksum, received;
        private byte[][] pending;

        /** Returns a complete validated table exactly once, or null while waiting or on replay. */
        public List<Process> accept(byte[] frame) {
            try {
                return receive(frame);
            } catch (RuntimeException failure) {
                dropPartial();
                throw failure;
            }
        }

        private List<Process> receive(byte[] frame) {
            require(
                    frame != null && frame.length > HEADER && frame.length <= MAX_FRAME,
                    "frame size");
            var reader = ByteBuffer.wrap(frame);
            require(reader.getInt() == MAGIC, "protocol mismatch");
            long next = reader.getLong();
            int size = reader.getInt();
            int crc = reader.getInt();
            int index = Short.toUnsignedInt(reader.getShort());
            int count = Short.toUnsignedInt(reader.getShort());
            require(
                    next > 0
                            && size >= 2
                            && size <= MAX_BYTES
                            && count == parts(size)
                            && index < count,
                    "invalid frame dimensions");
            require(reader.remaining() == Math.min(CHUNK, size - index * CHUNK), "fragment size");
            if (next < sequence || next == sequence && pending == null) return null;
            if (next > sequence) {
                sequence = next;
                expectedBytes = size;
                expectedChecksum = crc;
                pending = new byte[count][];
                received = 0;
            }
            require(expectedBytes == size && expectedChecksum == crc, "inconsistent fragment");
            if (pending[index] != null) {
                require(
                        Arrays.equals(
                                pending[index],
                                0,
                                pending[index].length,
                                frame,
                                HEADER,
                                frame.length),
                        "conflicting duplicate fragment");
                return null;
            }
            pending[index] = Arrays.copyOfRange(frame, HEADER, frame.length);
            if (++received < count) return null;
            byte[] data = new byte[size];
            for (int i = 0; i < count; i++)
                System.arraycopy(pending[i], 0, data, i * CHUNK, pending[i].length);
            dropPartial();
            require(checksum(data) == crc, "catalog checksum mismatch");
            var complete = decode(data);
            rules = complete.rules();
            return complete.recipes();
        }

        private void dropPartial() {
            pending = null;
            received = 0;
        }

        /** Releases both incomplete data and sequence state at a connection boundary. */
        public void reset() {
            dropPartial();
            rules = Gameplay.decode(Map.of());
            sequence = 0;
            expectedBytes = 0;
            expectedChecksum = 0;
        }
    }
}
