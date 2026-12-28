package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.machine.ProcessNode;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** GameTest probes use the same sided capabilities and NBT codec as a real world. */
record TablePorts(ServerLevel level, ProcessNode node) {
    boolean layout(Direction face, int itemCount, int fluidCount) {
        var items = level.getCapability(Capabilities.Item.BLOCK, node.getBlockPos(), face);
        var fluids = level.getCapability(Capabilities.Fluid.BLOCK, node.getBlockPos(), face);
        return (items == null ? 0 : items.size()) == itemCount
                && (fluids == null ? 0 : fluids.size()) == fluidCount;
    }

    int power(Direction face, int amount, boolean commit) {
        var port = level.getCapability(Capabilities.Energy.BLOCK, node.getBlockPos(), face);
        if (port == null) return 0;
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            int n = port.insert(amount, tx);
            if (commit) tx.commit();
            return n;
        }
    }

    int fluid(Direction face, String id, int amount, boolean commit) {
        var port = level.getCapability(Capabilities.Fluid.BLOCK, node.getBlockPos(), face);
        if (port == null) return 0;
        var stack = new FluidStack(Chemiera.fluid(id), Math.abs(amount));
        var medium = FluidResource.of(stack);
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            int n =
                    amount > 0
                            ? port.insert(medium, amount, tx)
                            : port.extract(medium, -amount, tx);
            if (commit) tx.commit();
            return n;
        }
    }

    boolean catalyst(Direction face, String name, boolean commit) {
        int slot = java.util.Arrays.binarySearch(node.getSlotsForFace(face), 12);
        if (slot < 0) return false;
        var port = level.getCapability(Capabilities.Item.BLOCK, node.getBlockPos(), face);
        if (port == null) return false;
        var stack = Chemiera.stack(name, 1);
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            int n = port.insert(slot, ItemResource.of(stack), 1, tx);
            if (commit) tx.commit();
            return n == 1;
        }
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
        return save().getLongOr(field, -1);
    }
}
