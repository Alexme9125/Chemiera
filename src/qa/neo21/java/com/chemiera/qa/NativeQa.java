package com.chemiera.qa;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Loader entry point packaged only for the isolated GameTest run. */
@Mod("chera_qa")
@GameTestHolder("chera_qa")
@PrefixGameTestTemplate(false)
public final class NativeQa {
    public NativeQa() {
        ProcessExtensionChecks.register();
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 150)
    public static void extensions(GameTestHelper helper) {
        ProcessExtensionChecks.run(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 250)
    public static void first_fertilizer(GameTestHelper helper) {
        NativeChecks.fertilizer(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 800)
    public static void linkage(GameTestHelper helper) {
        LinkedChecks.run(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 800)
    public static void recovery(GameTestHelper helper) {
        MachineChecks.recovery(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 320)
    public static void catalysis(GameTestHelper helper) {
        NativeChecks.catalysis(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 850)
    public static void copper(GameTestHelper helper) {
        NativeChecks.copper(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 80)
    public static void assembly(GameTestHelper helper) {
        NativeChecks.assembly(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 90)
    public static void earthworks(GameTestHelper helper) {
        NativeChecks.earthworks(helper);
    }

    @GameTest(templateNamespace = "chera_qa", template = "yard", timeoutTicks = 80)
    public static void oilfield(GameTestHelper helper) {
        OilChecks.run(helper);
    }
}
