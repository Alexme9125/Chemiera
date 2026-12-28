package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import com.machinera.mhera.api.MachineraExtensionProvider;
import com.machinera.mhera.content.FluidFuelRegistry;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.logistics.CellFamily;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Exposes sealed cells, fuels and early material steps in Machinera without patching it. */
public final class Integration implements MachineraExtensionProvider {
    private static boolean initialized;

    @Override
    public String id() {
        return "chera";
    }

    @Override
    public void register() {
        install();
    }

    static synchronized void install() {
        if (initialized) return;
        LegacyBridge.start();
        for (var e : Catalog.entries())
            if (e.kind().equals("fluid")) {
                CellFamily.registerNamedCell(
                        CellFamily.UNIVERSAL, "chera:" + e.id() + "_cell", "chera:" + e.id());
            }
        FluidFuelRegistry.registerSemifluidFuel("chera:diesel", 160, 1);
        FluidFuelRegistry.registerSemifluidFuel("chera:synthetic_diesel", 128, 1);
        FluidFuelRegistry.registerSemifluidFuel("chera:biodiesel", 112, 1);
        FluidFuelRegistry.registerSemifluidFuel("chera:premium_fuel", 224, 1);
        try (var r =
                new BufferedReader(
                        new InputStreamReader(
                                Objects.requireNonNull(
                                        Integration.class.getResourceAsStream(
                                                "/chera/workshop.tsv")),
                                StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] col = line.split("\t", -1);
                ProcessingMachine.registerAddon(
                        col[0],
                        new ProcessingMachine.Recipe(
                                col[1],
                                Integer.parseInt(col[2]),
                                col[3],
                                Integer.parseInt(col[4])));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        IndustrialRules.install();
        initialized = true;
    }
}
