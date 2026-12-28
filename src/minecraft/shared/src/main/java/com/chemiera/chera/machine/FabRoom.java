package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A controller at the north-west floor corner owns the air in a loaded, sealed cuboid. */
final class FabRoom {
    private FabRoom() {}

    record Room(Fabrication.Air air, List<ProcessNode> tools) {}

    private static int edge(ServerLevel level, BlockPos origin, Direction direction, int max) {
        int i = 1;
        while (i < max) {
            BlockPos pos = origin.relative(direction, i);
            if (!level.hasChunkAt(pos)
                    || !level.getBlockState(pos).is(Chemiera.block("clean_panel"))) break;
            i++;
        }
        return i;
    }

    // A closed second iron door two blocks away protects the room only in a sealed vestibule.
    private static boolean airlock(ServerLevel world, BlockPos door, Direction out) {
        BlockPos mid = door.relative(out);
        BlockPos far = mid.relative(out);
        if (!world.hasChunkAt(far)) return false;
        BlockState outer = world.getBlockState(far);
        if (!outer.is(Blocks.IRON_DOOR) || outer.getValue(BlockStateProperties.OPEN)) return false;
        for (Direction side : List.of(out.getClockWise(), out.getCounterClockWise())) {
            var wall = mid.relative(side);
            if (!world.hasChunkAt(wall) || !wall(world.getBlockState(wall))) return false;
        }
        return true;
    }

    private static boolean wall(BlockState state) {
        return state.is(Chemiera.block("clean_panel"))
                || state.is(Blocks.GLASS)
                || state.is(Chemiera.block("mhera:reinforced_glass"));
    }

    static Room scan(ProcessNode controller, ServerLevel level) {
        BlockPos start = controller.getBlockPos();
        int width = edge(level, start, Direction.EAST, 17);
        int depth = edge(level, start, Direction.SOUTH, 17);
        int height = edge(level, start, Direction.UP, 10);
        if (width < 5 || depth < 5 || height < 4) return null;
        List<ProcessNode> tools = new ArrayList<>();
        int filters = 0, doors = 0, running = 0;
        boolean breach = false;
        for (int x = 0; x < width; x++)
            for (int z = 0; z < depth; z++) {
                if (!level.hasChunkAt(start.offset(x, 0, z))) return null;
                for (int y = 0; y < height; y++) {
                    if (x + y + z == 0) continue;
                    BlockPos at = start.offset(x, y, z);
                    BlockState state = level.getBlockState(at);
                    boolean east = x == width - 1, south = z == depth - 1, top = y == height - 1;
                    boolean side = x == 0 || z == 0 || east || south;
                    if (!side && y != 0 && !top) {
                        if (state.getBlock() instanceof ProcessBlock b) {
                            if (b.machine().equals("cleanroom_controller")) return null;
                            if (Electronics.wafer(b.machine())
                                    && level.getBlockEntity(at) instanceof ProcessNode machine) {
                                tools.add(machine);
                                if (machine.value(8) == ProcessNode.RUNNING) running++;
                            }
                        }
                        continue;
                    }
                    if (wall(state)) continue;
                    if (top && !side && state.is(Chemiera.block("clean_filter"))) {
                        filters++;
                        continue;
                    }
                    if (side && y > 0 && !top && state.is(Blocks.IRON_DOOR)) {
                        doors++;
                        Direction out =
                                x == 0
                                        ? Direction.WEST
                                        : east
                                                ? Direction.EAST
                                                : z == 0 ? Direction.NORTH : Direction.SOUTH;
                        if (state.getValue(BlockStateProperties.OPEN) && !airlock(level, at, out))
                            breach = true;
                        continue;
                    }
                    // Sealed feed-throughs. Process tools themselves must be inside the room.
                    if (state.is(Chemiera.block("signal_wire"))
                            || state.getBlock() instanceof ProcessBlock b
                                    && (b.machine().equals("metering_valve")
                                            || b.machine().equals("power_cabinet"))) continue;
                    return null;
                }
            }
        if (filters == 0 || doors < 2) return null;
        return new Room(
                new Fabrication.Air(
                        (width - 2) * (height - 2) * (depth - 2), filters, running, breach),
                tools);
    }
}
