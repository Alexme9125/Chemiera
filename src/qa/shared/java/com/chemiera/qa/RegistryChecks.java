package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.gear.WorkshopGear;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.power.EuItems;
import java.util.List;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.LoggerFactory;

final class RegistryChecks {
    private RegistryChecks() {}

    private static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static void item(String id) {
        require(!Chemiera.stack(id, 1).isEmpty(), "Unregistered item " + id);
    }

    private static void mill(String type, String input, String output) {
        var result = ProcessingMachine.recipe(type, input);
        require(
                result != null && result.output().equals("chera:" + output),
                type + " " + input + " expected " + output + ", got " + result);
    }

    static void run() {
        int count = 0;
        for (var row : Catalog.processes()) {
            if (row.eco() && !Chemiera.eco()) continue;
            for (var lane : List.of(row.itemsIn(), row.itemsOut())) for (var p : lane) item(p.id());
            for (var lane : List.of(row.fluidsIn(), row.fluidsOut()))
                for (var p : lane)
                    require(
                            Chemiera.fluid(p.id()) != Fluids.EMPTY,
                            "Missing " + p.id() + " for " + row.id());
            if (!row.catalyst().isBlank()) item(row.catalyst());
            count++;
        }
        mill("compressor", "mhera:iron_dust", "iron_catalyst");
        mill("compressor", "chera:char_dust", "carbon_electrode");
        mill("compressor", "chera:aluminium_ingot", "aluminium_plate");
        mill("macerator", "chera:barite", "barite_powder");
        for (var part : List.of("helmet", "chestplate", "leggings", "boots")) {
            var engineer = Chemiera.stack("engineering_" + part, 1);
            var quantum = Chemiera.stack("mhera:quantum_" + part, 1);
            var fusion = Chemiera.stack("quantum_engineering_" + part, 1);
            EuItems.restoreEnergy(engineer, 3400);
            EuItems.restoreEnergy(quantum, 5200);
            require(
                    EuItems.stored(engineer) == 3400 && EuItems.stored(quantum) == 5200,
                    "Charge " + part);
            WorkshopGear.upgrade(fusion, new SimpleContainer(engineer, quantum));
            require(EuItems.stored(fusion) == 8600, "Fusion charge " + part);
        }
        LoggerFactory.getLogger("chera_qa")
                .info(
                        "CHERA-QA PASS integration {} active process definitions, 4 workshop recipes, 4 armour transfers, Ecolera={}",
                        count,
                        Chemiera.eco());
    }
}
