package com.chemiera.clientqa;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Entry point only for the isolated rendering check. */
@Mod("chera_qa")
public final class ClientQa {
    /** Registers the isolated tick probe. */
    public ClientQa() {
        var probe = new ResourcesProbe();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> probe.tick());
    }
}
