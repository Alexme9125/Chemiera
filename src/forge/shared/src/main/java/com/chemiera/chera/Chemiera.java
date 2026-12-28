package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.machine.Machines;
import com.chemiera.chera.vehicle.Fleet;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.*;

/** Chemiera's forge entry point. All ids originate in the common catalog. */
@Mod(Chemiera.MOD_ID)
public final class Chemiera extends Bindings {
    public static final String MOD_ID = "chera";
    static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, MOD_ID);
    static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, MOD_ID);
    static final List<Medium> MEDIA = new ArrayList<>();
    static final Map<String, Supplier<? extends Block>> controllers = new LinkedHashMap<>();

    static final class Medium {
        final String name;
        final Supplier<FluidType> type;
        final Supplier<ForgeFlowingFluid.Source> still;
        final Supplier<ForgeFlowingFluid.Flowing> flow;
        final Supplier<? extends Item> bucket;

        Medium(String path) {
            name = path;
            type =
                    TYPES.register(
                            path,
                            () ->
                                    new ChFluidType(
                                            FluidType.Properties.create()
                                                    .descriptionId("fluid_type.chera." + name),
                                            Catalog.fluidArt(name)));
            still = FLUIDS.register(path, () -> new ForgeFlowingFluid.Source(props()));
            flow = FLUIDS.register("flowing_" + path, () -> new ForgeFlowingFluid.Flowing(props()));
            bucket =
                    ITEMS.register(
                            path + "_bucket",
                            () ->
                                    new SealedBucket(
                                            still,
                                            properties(path)
                                                    .stacksTo(1)
                                                    .craftRemainder(Items.BUCKET)));
            ITEMS.register(path + "_cell", () -> new NamedCell(properties(path)));
        }

        private ForgeFlowingFluid.Properties props() {
            return new ForgeFlowingFluid.Properties(type, still, flow).bucket(bucket).tickRate(6);
        }
    }

    /** Optional routes are visible only with Ecolera installed. */
    public static boolean eco() {
        return loaded("ecera");
    }

    static boolean loaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    public Chemiera() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        boolean client = FMLEnvironment.dist == Dist.CLIENT;
        Integration.install();
        ProcessReload.install();
        com.chemiera.chera.sync.ProcessSync.install(client);
        if (client)
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                    (net.minecraftforge.event.entity.player.ItemTooltipEvent event) ->
                            LegacyStock.describe(event.getItemStack(), event.getToolTip()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem
                                event) -> {
                    if (LegacyStock.use(event.getEntity(), event.getHand())) {
                        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                        event.setCanceled(true);
                    }
                });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                net.minecraftforge.eventbus.api.EventPriority.LOWEST,
                (net.minecraftforge.event.TagsUpdatedEvent event) -> IndustrialRules.afterTags());
        bus.addListener(
                (net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                        event.enqueueWork(LegacyBridge::validate));
        for (var e : Catalog.entries()) {
            String path = e.id();
            if (e.kind().equals("fluid")) MEDIA.add(new Medium(path));
            else if (Content.block(e)) {
                var block = BLOCKS.register(path, () -> Content.make(e, blockProps()));
                if (e.kind().equals("machine")) controllers.put(path, block);
                ITEMS.register(path, () -> new BlockItem(block.get(), properties()));
            } else ITEMS.register(path, () -> Content.make(e, properties(path)));
        }
        TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        tab(bus);
        Machines.install(bus, controllers, client);
        Fleet.install(bus, client);
        Gear.install();
    }
}
