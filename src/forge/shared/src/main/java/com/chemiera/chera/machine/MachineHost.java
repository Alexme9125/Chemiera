package com.chemiera.chera.machine;

import com.machinera.mhera.access.MachinePortCache;
import com.machinera.mhera.access.ProcessingItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

abstract class MachineHost extends BlockEntity {
    private static final String ACTIVITY_KEY = "chera_catalyst_used";

    MachineHost(BlockPos pos, BlockState state) {
        super(Machines.entity(), pos, state);
    }

    private ProcessNode node() {
        return (ProcessNode) this;
    }

    static boolean same(ItemStack first, ItemStack second) {
        return ItemStack.isSameItemSameTags(first, second);
    }

    static int used(ItemStack item) {
        if (item.isEmpty()) return 0;
        var tag = item.getTag();
        return tag == null ? 0 : Math.max(0, tag.getInt(ACTIVITY_KEY));
    }

    static void mark(ItemStack item, int count) {
        item.getOrCreateTag().putInt(ACTIVITY_KEY, count);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, node().inventory);
        node().write(tag::putLong, tag::putString);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        node().inventory.clear();
        ContainerHelper.loadAllItems(tag, node().inventory);
        node().read(tag::getLong, tag::getString);
    }

    private final MachinePortCache cache = new MachinePortCache(this);

    public void invalidateMachinePorts() {
        cache.invalidate();
    }

    @Override
    public void invalidateCaps() {
        cache.invalidate();
        super.invalidateCaps();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (isRemoved()) return LazyOptional.empty();
        if (cap == ForgeCapabilities.ENERGY) return cache.energy(side).cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return cache.item(side, () -> new ProcessingItemPort(node(), side)).cast();
        }
        if (cap == ForgeCapabilities.FLUID_HANDLER && node().tanks.size() > 0) {
            return cache.fluid(side, () -> new MachineFluids(node())).cast();
        }
        return super.getCapability(cap, side);
    }
}
