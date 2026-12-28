package com.chemiera.qa;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** NeoForge's data-backed GameTest registration is used only in the QA source set. */
@Mod("chera_qa")
public final class NativeQa {
    private static final Map<String, Consumer<GameTestHelper>> CASES =
            Map.of(
                    "first_fertilizer", NativeChecks::fertilizer,
                    "catalysis", NativeChecks::catalysis,
                    "recovery", MachineChecks::recovery,
                    "extensions", ProcessExtensionChecks::run,
                    "linkage", LinkedChecks::run,
                    "copper", NativeChecks::copper,
                    "assembly", NativeChecks::assembly,
                    "oilfield", OilChecks::run,
                    "earthworks", NativeChecks::earthworks);

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("chera_qa", path);
    }

    /** Registers the native test functions separately from the release registries. */
    public NativeQa(IEventBus bus) {
        ProcessExtensionChecks.register();
        var functions = DeferredRegister.create(Registries.TEST_FUNCTION, "chera_qa");
        CASES.forEach((name, action) -> functions.register(name, () -> action));
        functions.register(bus);
        bus.addListener(
                RegisterGameTestsEvent.class,
                event -> {
                    var environment = event.registerEnvironment(id("chemiera"));
                    for (String name : CASES.keySet()) {
                        var key = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
                        var definition = new TestData<>(environment, id("yard"), 850, 1, true);
                        event.registerTest(id(name), new FunctionGameTestInstance(key, definition));
                    }
                });
    }
}
