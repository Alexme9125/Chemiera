package com.chemiera.chera.machine;

import com.machinera.mhera.power.CableConnectable;
import com.machinera.mhera.wrench.WrenchTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Process controller. Its block state owns orientation and activity, never the batch itself. */
public final class ProcessBlock extends ProcessBlockBase
        implements EntityBlock, CableConnectable, WrenchTarget {
    /** Active indicator for model switching. */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    /** Three mechanical positions for the walking beam. */
    public static final IntegerProperty STROKE = IntegerProperty.create("stroke", 0, 2);

    private final String machine;

    /** Creates a horizontal process controller. */
    public ProcessBlock(String id, BlockBehaviour.Properties properties) {
        super(properties);
        machine = id;
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                        .setValue(STROKE, 1)
                        .setValue(ACTIVE, false));
    }

    /** Bare machine id used in the process catalog. */
    public String machine() {
        return machine;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, ACTIVE, STROKE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(
                        BlockStateProperties.HORIZONTAL_FACING,
                        context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation turn) {
        return state.setValue(
                BlockStateProperties.HORIZONTAL_FACING,
                turn.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public boolean connectsCable(BlockState state, Direction side) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProcessNode(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != Machines.entity()) return null;
        return (l, pos, s, block) -> {
            if (block instanceof ProcessNode node) node.tickMachine(server, s);
        };
    }
}
