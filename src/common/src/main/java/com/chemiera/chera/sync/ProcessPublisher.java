package com.chemiera.chera.sync;

import com.chemiera.chera.data.Catalog;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * The current server owns its sequence counter. Only the server thread calls send, taking a fresh
 * player list on each dispatch instead of retaining players or connections between reloads.
 */
final class ProcessPublisher<S, P> {
    private final Predicate<P> eligible;
    private final BiConsumer<P, byte[]> deliver;
    private volatile S current;
    private long serial;

    ProcessPublisher(Predicate<P> eligible, BiConsumer<P, byte[]> deliver) {
        this.eligible = eligible;
        this.deliver = deliver;
    }

    S current() {
        return current;
    }

    void started(S server) {
        if (current == server) return;
        serial = 0;
        current = server;
    }

    void stopped(S server) {
        if (current == server) {
            current = null;
            serial = 0;
        }
    }

    void send(S server, List<P> targets) {
        if (server == null || server != current) return;
        List<byte[]> frames = null;
        for (var player : List.copyOf(targets)) {
            if (!eligible.test(player)) continue;
            if (frames == null) frames = ProcessWire.frames(++serial, Catalog.processes());
            for (var frame : frames) deliver.accept(player, frame);
        }
    }
}
