package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Single controller type shared by Chemiera machines. */
public final class Machines {
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "chera");
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, "chera");
    private static Supplier<BlockEntityType<ProcessNode>> type;
    private static Supplier<MenuType<ProcessMenu>> menu;

    private Machines() {}

    /** Attach the controller, menu and platform bridges after declaring all controller blocks. */
    public static void install(
            IEventBus bus,
            Map<String, ? extends Supplier<? extends Block>> blocks,
            boolean client) {
        type =
                ENTITIES.register(
                        "process",
                        () -> {
                            Block[] hosts =
                                    blocks.values().stream()
                                            .map(Supplier::get)
                                            .filter(b -> b instanceof ProcessBlock)
                                            .toArray(Block[]::new);
                            return MachineHost.build(hosts);
                        });
        menu =
                MENUS.register(
                        "process",
                        () ->
                                new MenuType<>(
                                        (IContainerFactory<ProcessMenu>) ProcessMenu::fromBuffer,
                                        FeatureFlags.DEFAULT_FLAGS));
        ENTITIES.register(bus);
        MENUS.register(bus);
        MachineHost.bind(bus);
        if (client) Client.install(bus);
    }

    /** Native controller block entity type. */
    public static BlockEntityType<ProcessNode> entity() {
        return type.get();
    }

    /** Default processing screen menu type. */
    public static MenuType<ProcessMenu> menu() {
        return menu.get();
    }

    static void show(ProcessNode n, ServerPlayer player) {
        player.openMenu(n, buf -> ProcessMenu.writeOpeningData(buf, n));
    }

    static int fluidIndex(String id) {
        return id.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(Chemiera.fluid(id));
    }

    static String fluidKey(int index) {
        return index <= 0 ? "" : Chemiera.fluidId(BuiltInRegistries.FLUID.byId(index));
    }

    private static final class Client {
        static void install(IEventBus bus) {
            bus.addListener(
                    net.neoforged.neoforge.client.event.RegisterMenuScreensEvent.class,
                    event -> event.register(menu(), ProcessScreen::new));
        }
    }
}
