package com.chemiera.chera.sync;

import com.chemiera.chera.sync.ProcessSync.Frame;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;

final class ProcessPayload {
    private ProcessPayload() {}

    static void install(IEventBus bus, boolean client) {
        bus.addListener(
                RegisterPayloadHandlersEvent.class,
                event ->
                        event.registrar(ProcessWire.VERSION)
                                .executesOn(HandlerThread.MAIN)
                                .playToClient(
                                        Frame.TYPE,
                                        Frame.CODEC,
                                        (frame, ctx) -> {
                                            if (client)
                                                ProcessClient.receive(
                                                        ctx.connection(), frame.bytes());
                                        }));
    }
}
