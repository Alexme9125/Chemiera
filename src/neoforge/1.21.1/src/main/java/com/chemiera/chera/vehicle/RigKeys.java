package com.chemiera.chera.vehicle;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

final class RigKeys {
    static RigControls keys(RegisterKeyMappingsEvent event) {
        var category = "key.categories.chera.driving";
        return new RigControls(
                (name, code) -> new KeyMapping(name, code, category), event::register);
    }
}
