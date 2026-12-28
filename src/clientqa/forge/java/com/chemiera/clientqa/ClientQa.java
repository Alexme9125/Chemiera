package com.chemiera.clientqa;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

/** Entry point only for the isolated rendering check. */
@Mod("chera_qa")
public final class ClientQa {
    /** Registers the isolated tick probe. */
    public ClientQa() {
        var probe = new ResourcesProbe();
        MinecraftForge.EVENT_BUS.addListener(
                (TickEvent.ClientTickEvent event) -> {
                    if (event.phase == TickEvent.Phase.END) probe.tick();
                });
    }
}
