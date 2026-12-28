package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.machine.Machines;
import com.chemiera.chera.vehicle.Fleet;
import com.machinera.mhera.logistics.CellItem;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;

/** Chemiera's neoforge entry point. All ids originate in the common catalog. */
@Mod(Chemiera.MOD_ID)
public final class Chemiera extends Bindings {
    public static final String MOD_ID = "chera";
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, MOD_ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, MOD_ID);
    static final List<Medium> MEDIA = new ArrayList<>();
    static final Map<String, Supplier<? extends Block>> controllers = new LinkedHashMap<>();

    static final class Medium {
        final String name;
        final Supplier<FluidType> type;
        final Supplier<BaseFlowingFluid.Source> still;
        final Supplier<BaseFlowingFluid.Flowing> flow;
        final Supplier<? extends Item> bucket;

        Medium(String path) {
            name = path;
            type =
                    TYPES.register(
                            path,
                            () ->
                                    new FluidType(
                                            FluidType.Properties.create()
                                                    .descriptionId("fluid_type.chera." + name)));
            still = FLUIDS.register(path, () -> new BaseFlowingFluid.Source(props()));
            flow = FLUIDS.register("flowing_" + path, () -> new BaseFlowingFluid.Flowing(props()));
            bucket =
                    ITEMS.registerItem(
                            path + "_bucket",
                            p ->
                                    new SealedBucket(
                                            still.get(),
                                            p.stacksTo(1).craftRemainder(Items.BUCKET)));
            ITEMS.registerItem(path + "_cell", CellItem::new);
        }

        private BaseFlowingFluid.Properties props() {
            return new BaseFlowingFluid.Properties(type, still, flow).bucket(bucket).tickRate(6);
        }
    }

    /** Optional routes are visible only with Ecolera installed. */
    public static boolean eco() {
        return loaded("ecera");
    }

    static boolean loaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    public Chemiera(IEventBus bus, ModContainer container, Dist dist) {
        boolean client = dist == Dist.CLIENT;
        Integration.install();
        ProcessReload.install();
        com.chemiera.chera.sync.ProcessSync.install(bus, client);
        if (client)
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                    net.neoforged.neoforge.event.entity.player.ItemTooltipEvent.class,
                    event -> LegacyStock.describe(event.getItemStack(), event.getToolTip()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem.class,
                event -> {
                    if (LegacyStock.use(event.getEntity(), event.getHand())) {
                        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                        event.setCanceled(true);
                    }
                });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.LOWEST,
                net.neoforged.neoforge.event.TagsUpdatedEvent.class,
                event -> IndustrialRules.afterTags());
        bus.addListener(
                (net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                        event.enqueueWork(LegacyBridge::validate));
        for (var e : Catalog.entries()) {
            String path = e.id();
            if (e.kind().equals("fluid")) MEDIA.add(new Medium(path));
            else if (Content.block(e)) {
                var block = BLOCKS.registerBlock(path, p -> Content.make(e, p));
                if (e.kind().equals("machine")) controllers.put(path, block);
                ITEMS.registerSimpleBlockItem(block);
            } else ITEMS.registerItem(path, p -> Content.make(e, p));
        }
        TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(
                "main",
                () ->
                        CreativeModeTab.builder()
                                .title(Component.translatable("itemGroup.chera"))
                                .icon(() -> stack("catalytic_pool", 1))
                                .displayItems(
                                        (params, out) ->
                                                ITEMS.getEntries().stream()
                                                        .filter(
                                                                e ->
                                                                        !com.chemiera.chera.data
                                                                                .LegacyMaterials
                                                                                .hidden(
                                                                                        e.getId()
                                                                                                .getPath()))
                                                        .forEach(e -> out.accept(e.get())))
                                .build());
        TABS.register(bus);
        bus.addListener(
                RegisterCapabilitiesEvent.class,
                event ->
                        SealedBucket.registerCapabilities(
                                event,
                                MEDIA.stream().map(m -> m.bucket.get()).toArray(Item[]::new)));
        if (client) FluidClient.install(bus);
        Machines.install(bus, controllers, client);
        Fleet.install(bus, client);
        Gear.install();
    }
}
