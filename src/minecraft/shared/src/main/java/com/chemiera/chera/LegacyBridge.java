package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.LegacyMaterials;
import com.machinera.mhera.content.IndustrialFluid;
import com.machinera.mhera.content.IndustrialMaterials;
import com.machinera.mhera.content.PortableEquipment;
import java.util.HashSet;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.LoggerFactory;

/** Host descriptors are available during extension discovery, ahead of native registry freeze. */
final class LegacyBridge {
    private LegacyBridge() {}

    static void start() {
        var missing = new HashSet<>(LegacyMaterials.materials().keySet());
        for (var fluid : IndustrialFluid.ALL) missing.remove(fluid.path());
        missing.removeAll(IndustrialMaterials.ADDITIONAL);
        for (var item : PortableEquipment.values()) missing.remove(item.path);
        if (LegacyMaterials.select(missing)) Catalog.refresh();
    }

    /**
     * Inspect the actual loader registries once all items and source fluids have been registered.
     */
    static void validate() {
        var missing = new HashSet<String>();
        LegacyMaterials.materials()
                .forEach(
                        (path, entry) -> {
                            boolean fluid = entry.kind().equals("fluid");
                            String primary = "mhera:" + path, saved = "chera:" + entry.id();
                            if (fluid
                                    ? Chemiera.fluid(primary) == Fluids.EMPTY
                                    : Chemiera.item(primary) == Items.AIR) missing.add(path);
                            if (fluid
                                    ? Chemiera.fluid(saved) == Fluids.EMPTY
                                            || Chemiera.item(saved + "_bucket") == Items.AIR
                                            || Chemiera.item(saved + "_cell") == Items.AIR
                                    : Chemiera.item(saved) == Items.AIR)
                                throw new IllegalStateException(
                                        "Missing retained Chemiera material " + saved);
                        });
        if (LegacyMaterials.select(missing)) Catalog.refresh();
        LoggerFactory.getLogger("Chemiera")
                .info(
                        "Machinera material profile: {} compatibility products {}",
                        missing.size(),
                        missing);
    }
}
