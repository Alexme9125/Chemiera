package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Single controller type shared by Chemiera machines. */
public final class Machines {
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "chera");
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, "chera");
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
                            return BlockEntityType.Builder.of(ProcessNode::new, hosts).build(null);
                        });
        menu = MENUS.register("process", () -> IForgeMenuType.create(ProcessMenu::fromBuffer));
        ENTITIES.register(bus);
        MENUS.register(bus);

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
        NetworkHooks.openScreen(player, n, buf -> ProcessMenu.writeOpeningData(buf, n));
    }

    static int fluidIndex(String id) {
        return id.isEmpty() ? 0 : FluidIndex.number(Chemiera.fluid(id));
    }

    static String fluidKey(int index) {
        return index <= 0 ? "" : Chemiera.fluidId(FluidIndex.fluid(index));
    }

    private static final class Client {
        static void install(IEventBus bus) {
            bus.addListener(Client::setup);
        }

        private static void setup(
                net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
            event.enqueueWork(
                    () ->
                            net.minecraft.client.gui.screens.MenuScreens.register(
                                    menu(), ProcessScreen::new));
        }
    }
}
