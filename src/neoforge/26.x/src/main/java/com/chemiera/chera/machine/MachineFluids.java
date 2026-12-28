package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.machinera.mhera.access.MachinePorts;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Shared transaction boundary for tank transfers, including simulation and rollback. */
final class MachineFluids extends SnapshotJournal<FluidBank.Snapshot>
        implements ResourceHandler<FluidResource> {
    private final ProcessNode node;
    private final FluidBank bank;

    MachineFluids(ProcessNode node) {
        this.node = node;
        bank = node.tanks;
    }

    static boolean exchange(ProcessNode node, Player player, InteractionHand hand, Direction side) {
        return FluidUtil.interactWithFluidHandler(
                player,
                hand,
                node.getBlockPos(),
                MachinePorts.fluid(node, side, new MachineFluids(node)),
                null);
    }

    @Override
    protected FluidBank.Snapshot createSnapshot() {
        return bank.copy();
    }

    @Override
    protected void revertToSnapshot(FluidBank.Snapshot snapshot) {
        bank.restore(snapshot);
    }

    @Override
    protected void onRootCommit(FluidBank.Snapshot snapshot) {
        node.setChanged();
    }

    @Override
    public int size() {
        return bank.size();
    }

    @Override
    public int insert(int slot, FluidResource fluid, int amount, TransactionContext tx) {
        if (!isValid(slot, fluid) || amount <= 0) return 0;
        int lane = bank.lane(slot);
        String id = Chemiera.fluidId(fluid.toStack(1).getFluid());
        int n = bank.insert(lane, id, amount, false);
        if (n <= 0) return 0;
        updateSnapshots(tx);
        return bank.insert(lane, id, n, true);
    }

    @Override
    public int extract(int slot, FluidResource fluid, int amount, TransactionContext tx) {
        int lane = bank.lane(slot);
        if (lane < FluidBank.OUTPUT
                || amount <= 0
                || fluid.isEmpty()
                || !getResource(slot).equals(fluid)) return 0;
        updateSnapshots(tx);
        return bank.extract(lane, bank.id(lane), amount, true);
    }

    @Override
    public FluidResource getResource(int slot) {
        int lane = bank.lane(slot);
        if (lane < 0 || bank.capacity(lane) == 0 || bank.count(lane) == 0)
            return FluidResource.EMPTY;
        var fluid = Chemiera.fluid(bank.id(lane));
        return fluid == Fluids.EMPTY
                ? FluidResource.EMPTY
                : FluidResource.of(new FluidStack(fluid, bank.count(lane)));
    }

    @Override
    public long getAmountAsLong(int slot) {
        int lane = bank.lane(slot);
        return lane >= 0 ? bank.count(lane) : 0;
    }

    @Override
    public long getCapacityAsLong(int slot, FluidResource resource) {
        return bank.capacity(bank.lane(slot));
    }

    @Override
    public boolean isValid(int slot, FluidResource resource) {
        return !resource.isEmpty()
                && resource.getComponentsPatch().isEmpty()
                && bank.accepts(bank.lane(slot), Chemiera.fluidId(resource.toStack(1).getFluid()));
    }
}
