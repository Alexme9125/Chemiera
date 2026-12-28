package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.machine.ProcessNode;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** GameTest probes use the same sided capabilities and NBT codec as a real world. */
record TablePorts(ServerLevel level, ProcessNode node) {
    boolean layout(Direction face, int itemCount, int fluidCount) {
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, node.getBlockPos(), face);
        var fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, node.getBlockPos(), face);
        return (items == null ? 0 : items.getSlots()) == itemCount
                && (fluids == null ? 0 : fluids.getTanks()) == fluidCount;
    }

    int power(Direction face, int amount, boolean commit) {
        var port = level.getCapability(Capabilities.EnergyStorage.BLOCK, node.getBlockPos(), face);
        if (port == null) return 0;
        return port.receiveEnergy(amount, !commit);
    }

    int fluid(Direction face, String id, int amount, boolean commit) {
        var port = level.getCapability(Capabilities.FluidHandler.BLOCK, node.getBlockPos(), face);
        if (port == null) return 0;
        var stack = new FluidStack(Chemiera.fluid(id), Math.abs(amount));
        var action = commit ? FluidAction.EXECUTE : FluidAction.SIMULATE;
        return amount > 0 ? port.fill(stack, action) : port.drain(stack, action).getAmount();
    }

    boolean catalyst(Direction face, String name, boolean commit) {
        int slot = java.util.Arrays.binarySearch(node.getSlotsForFace(face), 12);
        if (slot < 0) return false;
        var port = level.getCapability(Capabilities.ItemHandler.BLOCK, node.getBlockPos(), face);
        if (port == null) return false;
        var stack = Chemiera.stack(name, 1);
        return port.insertItem(slot, stack, !commit).isEmpty();
    }

    CompoundTag save() {
        return node.saveWithFullMetadata(level.registryAccess());
    }

    ProcessNode restore(CompoundTag tag) {
        return (ProcessNode)
                BlockEntity.loadStatic(
                        node.getBlockPos(), node.getBlockState(), tag, level.registryAccess());
    }

    long number(String field) {
        return save().getLong(field);
    }
}
