package com.chemiera.chera.machine;

import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachinePorts;
import com.machinera.mhera.access.ProcessingItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

abstract class MachineHost extends BlockEntity {
    private static final String ACTIVITY_KEY = "chera_catalyst_used";

    MachineHost(BlockPos pos, BlockState state) {
        super(Machines.entity(), pos, state);
    }

    private ProcessNode node() {
        return (ProcessNode) this;
    }

    static boolean same(ItemStack first, ItemStack second) {
        return ItemStack.isSameItemSameComponents(first, second);
    }

    static int used(ItemStack item) {
        if (item.isEmpty()) return 0;
        var info = item.get(DataComponents.CUSTOM_DATA);
        return info == null ? 0 : Math.max(0, info.copyTag().getInt(ACTIVITY_KEY));
    }

    static void mark(ItemStack item, int count) {
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putInt(ACTIVITY_KEY, count));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        ContainerHelper.saveAllItems(tag, node().inventory, lookup);
        node().write(tag::putLong, tag::putString);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        node().inventory.clear();
        ContainerHelper.loadAllItems(tag, node().inventory, lookup);
        node().read(tag::getLong, tag::getString);
    }

    static BlockEntityType<ProcessNode> build(Block[] blocks) {
        return BlockEntityType.Builder.of(ProcessNode::new, blocks).build(null);
    }

    static void bind(IEventBus bus) {
        bus.addListener(
                RegisterCapabilitiesEvent.class,
                e -> {
                    e.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            Machines.entity(),
                            (be, side) -> MachinePorts.energy(be, side));
                    e.registerBlockEntity(
                            Capabilities.ItemHandler.BLOCK,
                            Machines.entity(),
                            (be, side) ->
                                    MachineAccess.connects(be, side)
                                            ? MachinePorts.item(
                                                    be, side, new ProcessingItemPort(be, side))
                                            : null);
                    e.registerBlockEntity(
                            Capabilities.FluidHandler.BLOCK,
                            Machines.entity(),
                            (be, side) ->
                                    be.tanks.size() > 0 && MachineAccess.connects(be, side)
                                            ? MachinePorts.fluid(be, side, new MachineFluids(be))
                                            : null);
                });
    }

    public void invalidateMachinePorts() {
        invalidateCapabilities();
    }
}
