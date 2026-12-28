package com.chemiera.chera.machine;

import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachinePorts;
import com.machinera.mhera.access.ProcessingItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
        return info == null ? 0 : Math.max(0, info.copyTag().getIntOr(ACTIVITY_KEY, 0));
    }

    static void mark(ItemStack item, int count) {
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putInt(ACTIVITY_KEY, count));
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Inventory", ItemStack.OPTIONAL_CODEC.listOf(), node().inventory);
        node().write(out::putLong, out::putString);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        var items =
                in.read("Inventory", ItemStack.OPTIONAL_CODEC.listOf()).orElse(java.util.List.of());
        for (int i = 0; i < node().inventory.size(); i++) {
            node().inventory.set(i, i < items.size() ? items.get(i) : ItemStack.EMPTY);
        }
        node().read(key -> in.getLongOr(key, 0), key -> in.getStringOr(key, ""));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            net.minecraft.world.Containers.dropContents(level, pos, node());
            node().clearContent();
        }
    }

    static BlockEntityType<ProcessNode> build(Block[] blocks) {
        return new BlockEntityType<>(ProcessNode::new, blocks);
    }

    static void bind(IEventBus bus) {
        bus.addListener(
                RegisterCapabilitiesEvent.class,
                e -> {
                    e.registerBlockEntity(
                            Capabilities.Energy.BLOCK,
                            Machines.entity(),
                            (be, side) -> MachinePorts.energy(be, side));
                    e.registerBlockEntity(
                            Capabilities.Item.BLOCK,
                            Machines.entity(),
                            (be, side) ->
                                    MachineAccess.connects(be, side)
                                            ? MachinePorts.item(
                                                    be, side, new ProcessingItemPort(be, side))
                                            : null);
                    e.registerBlockEntity(
                            Capabilities.Fluid.BLOCK,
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
