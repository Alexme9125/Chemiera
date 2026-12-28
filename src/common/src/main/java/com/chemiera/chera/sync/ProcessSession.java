package com.chemiera.chera.sync;

import com.chemiera.chera.data.Catalog;

/** Client-thread state keyed by the actual play connection, never by an ID from a packet. */
final class ProcessSession {
    private final ProcessWire.Receiver receiver = new ProcessWire.Receiver();
    private Object remote;
    private boolean published;

    void login(Object connection, boolean integrated) {
        if (connection == remote && !integrated) return;
        logout(null);
        if (!integrated) remote = connection;
    }

    void accept(Object connection, byte[] frame) {
        if (connection == null || connection != remote) return;
        var complete = receiver.accept(frame);
        if (complete == null) return;
        com.chemiera.chera.api.ChemieraApi.remote(complete, receiver.rules());
        published = true;
    }

    void logout(Object connection) {
        if (connection != null && connection != remote) return;
        remote = null;
        receiver.reset();
        if (published) Catalog.clearRemote();
        published = false;
    }
}
