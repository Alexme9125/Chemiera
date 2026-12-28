package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Carries out transfers on a copy. The caller only adopts a non-null result. */
final class ContainerFluid {
    private ContainerFluid() {}

    static ItemStack move(ProcessNode node, int lane, ItemStack stack, boolean pour) {
        var bank = node.tanks;
        var probe = stack.copy();
        probe.setCount(1);
        var handler = probe.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) return null;
        if (pour) {
            int room = bank.capacity(lane) - bank.count(lane);
            if (room <= 0) return null;
            var candidate = handler.drain(room, FluidAction.SIMULATE);
            if (candidate.isEmpty() || !candidate.getComponentsPatch().isEmpty()) return null;
            String id = Chemiera.fluidId(candidate.getFluid());
            if (!bank.accepts(lane, id)) return null;
            var transfer = handler.drain(candidate, FluidAction.EXECUTE);
            if (transfer.isEmpty()
                    || !id.equals(Chemiera.fluidId(transfer.getFluid()))
                    || transfer.getAmount() > room) return null;
            bank.insert(lane, id, transfer.getAmount(), true);
        } else {
            int amount = bank.count(lane);
            if (amount <= 0) return null;
            int n =
                    handler.fill(
                            new FluidStack(Chemiera.fluid(bank.id(lane)), amount),
                            FluidAction.EXECUTE);
            if (n <= 0 || n > amount) return null;
            bank.set(lane, bank.id(lane), amount - n);
        }
        return handler.getContainer().copy();
    }
}
