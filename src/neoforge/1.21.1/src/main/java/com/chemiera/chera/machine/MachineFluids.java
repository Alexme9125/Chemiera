package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.machinera.mhera.access.MachinePorts;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Rejects decorated fluids rather than silently discarding their components. */
final class MachineFluids implements IFluidHandler {
    private final ProcessNode owner;
    private final FluidBank bank;

    MachineFluids(ProcessNode owner) {
        this.owner = owner;
        this.bank = owner.tanks;
    }

    static boolean exchange(ProcessNode node, Player player, InteractionHand hand, Direction side) {
        return FluidUtil.interactWithFluidHandler(
                player, hand, MachinePorts.fluid(node, side, new MachineFluids(node)));
    }

    @Override
    public int getTanks() {
        return bank.size();
    }

    @Override
    public int getTankCapacity(int slot) {
        return bank.capacity(bank.lane(slot));
    }

    @Override
    public FluidStack getFluidInTank(int slot) {
        int i = bank.lane(slot);
        if (i < 0 || bank.count(i) < 1 || bank.capacity(i) == 0) return FluidStack.EMPTY;
        var fluid = Chemiera.fluid(bank.id(i));
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, bank.count(i));
    }

    private static boolean ordinary(FluidStack request) {
        return !request.isEmpty() && request.getComponentsPatch().isEmpty();
    }

    @Override
    public boolean isFluidValid(int slot, FluidStack request) {
        return ordinary(request)
                && bank.accepts(bank.lane(slot), Chemiera.fluidId(request.getFluid()));
    }

    @Override
    public int fill(FluidStack request, FluidAction action) {
        if (!ordinary(request)) return 0;
        String id = Chemiera.fluidId(request.getFluid());
        for (int i = 0; i < owner.layout.inputFluids(); i++) {
            int n = bank.insert(i, id, request.getAmount(), action.execute());
            if (n > 0) {
                if (action.execute()) owner.setChanged();
                return n;
            }
        }
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack request, FluidAction action) {
        return ordinary(request)
                ? take(Chemiera.fluidId(request.getFluid()), request.getAmount(), action)
                : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int max, FluidAction action) {
        return take("", max, action);
    }

    private FluidStack take(String expected, int amount, FluidAction action) {
        for (int i = FluidBank.OUTPUT; i < FluidBank.SIZE; ++i) {
            if (bank.count(i) <= 0) continue;
            var fluid = Chemiera.fluid(bank.id(i));
            if (fluid == Fluids.EMPTY) continue;
            int n = bank.extract(i, expected, amount, action.execute());
            if (n > 0) {
                if (action.execute()) owner.setChanged();
                return new FluidStack(fluid, n);
            }
        }
        return FluidStack.EMPTY;
    }
}
