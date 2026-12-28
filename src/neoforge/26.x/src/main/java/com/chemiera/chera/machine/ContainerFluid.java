package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Carries out transfers on a copy. The caller only adopts a non-null result. */
final class ContainerFluid {
    private ContainerFluid() {}

    static ItemStack move(ProcessNode node, int lane, ItemStack stack, boolean pour) {
        var bank = node.tanks;
        var probe = stack.copy();
        probe.setCount(1);

        var scratch = new SimpleContainer(probe);
        var handler =
                ItemAccess.forHandlerIndex(VanillaContainerWrapper.of(scratch), 0)
                        .getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) return null;
        try (var tx = Transaction.open(Transaction.getCurrentOpenedTransaction())) {
            if (pour) {
                for (int i = 0; i < handler.size(); i++) {
                    var fluid = handler.getResource(i);
                    if (fluid.isEmpty() || !fluid.getComponentsPatch().isEmpty()) continue;
                    String id = Chemiera.fluidId(fluid.toStack(1).getFluid());
                    int room = bank.insert(lane, id, handler.getAmountAsInt(i), false);
                    if (room <= 0) continue;
                    int n = handler.extract(i, fluid, room, tx);
                    if (n <= 0) return null;
                    tx.commit();
                    bank.insert(lane, id, n, true);
                    return scratch.getItem(0).copy();
                }
                return null;
            }
            int amount = bank.count(lane);
            if (amount <= 0) return null;
            var fluid = new FluidStack(Chemiera.fluid(bank.id(lane)), amount);
            int n = handler.insert(FluidResource.of(fluid), amount, tx);
            if (n <= 0) return null;
            tx.commit();
            bank.set(lane, bank.id(lane), amount - n);
            return scratch.getItem(0).copy();
        }
    }
}
