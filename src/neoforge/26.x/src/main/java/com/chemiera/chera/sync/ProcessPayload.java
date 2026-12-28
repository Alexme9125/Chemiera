package com.chemiera.chera.sync;

import com.chemiera.chera.sync.ProcessSync.Frame;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;

final class ProcessPayload {
    private ProcessPayload() {}

    static void install(IEventBus bus, boolean client) {
        bus.addListener(
                RegisterPayloadHandlersEvent.class,
                event ->
                        event.registrar(ProcessWire.VERSION).playToClient(Frame.TYPE, Frame.CODEC));
        if (client) Client.install(bus);
    }

    private static final class Client {
        static void install(IEventBus bus) {
            bus.addListener(
                    RegisterClientPayloadHandlersEvent.class,
                    event ->
                            event.register(
                                    Frame.TYPE,
                                    HandlerThread.MAIN,
                                    (frame, ctx) ->
                                            ProcessClient.receive(
                                                    ctx.connection(), frame.bytes())));
        }
    }
}
