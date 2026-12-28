package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.OilField;
import com.chemiera.chera.machine.Plant;
import com.chemiera.chera.machine.ProcessNode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/** A single disposable GameTest dimension contains two production wells in the same deposit. */
final class OilChecks {
    private OilChecks() {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Oil QA: " + message);
    }

    private static ProcessNode install(ServerLevel level, BlockPos at, String id) {
        check(level.getBlockState(at).isAir(), "Test column must be empty");
        level.setBlock(at, Chemiera.block(id).defaultBlockState(), 3);
        var node = (ProcessNode) level.getBlockEntity(at);
        check(node != null && node.machine().equals(id), "No " + id);
        check(node.receive(65_536) == 65_536, "Power rejected");
        return node;
    }

    private static ProcessNode drill(ServerLevel level, BlockPos pos, List<BlockPos> cleanup) {
        cleanup.add(pos);
        var derrick = install(level, pos, "drilling_rig");
        check(Plant.factor(derrick, level) == 0, "Bare drill accepted");
        for (var segment : Plant.plan(derrick)) {
            var at = segment.pos();
            check(level.getBlockState(at).isAir(), "Derrick columns overlap");
            cleanup.add(at);
            level.setBlock(at, Chemiera.block(segment.block()).defaultBlockState(), 3);
        }
        check(Plant.factor(derrick, level) == 1, "Derrick missing structural parts");
        derrick.setItem(0, Chemiera.stack("mhera:mining_pipe", 8));
        derrick.setItem(1, Chemiera.stack("drilling_mud", 1));
        for (int i = 0; i < 599; ++i) Plant.tick(derrick, level);
        check(
                derrick.getItem(0).getCount() == 8 && derrick.getItem(1).getCount() == 1,
                "Drilling consumed supplies early");
        Plant.tick(derrick, level);
        check(
                derrick.isEmpty() && derrick.feStored() == 65_536 - 600 * 96,
                "Bore did not consume pipes, mud, and 57,600 FE");
        level.removeBlock(pos, false);
        return install(level, pos, "pumpjack");
    }

    static void run(GameTestHelper helper) {
        check(Boolean.getBoolean("chera.qa.run"), "Requires a dedicated QA world");
        ServerLevel level = helper.getLevel();
        // GameTest positions are random. Select a reproducible oil-bearing region from the seed.
        int region = 0;
        while (region < 128 && OilField.initial(level.getSeed(), OilField.key(region, 1)) == 0)
            region++;
        check(region < 128, "No deposit in the first 128 regions");
        int initial = OilField.initial(level.getSeed(), OilField.key(region, 1));
        int limit = new OilField(initial).rate();
        var start = new BlockPos(region * 128 + 4, 212, 136);
        level.getChunk(start);
        var cleanup = new ArrayList<BlockPos>();
        try {
            var dry = start.east(8);
            cleanup.add(dry);
            var probe = install(level, dry, "pumpjack");
            Plant.tick(probe, level);
            check(probe.feStored() == 65_536, "An undrilled well used energy");
            var first = drill(level, start, cleanup);
            var second = drill(level, start.east(4), cleanup);
            // Invoke the production tick without advancing world time. Regardless of pump count,
            // the entire region gets just one second's allowance.
            for (int step = 0; step < 25; ++step) {
                Plant.tick(first, level);
                Plant.tick(second, level);
            }
            int a =
                    new TablePorts(level, first)
                            .fluid(Direction.DOWN, "chera:crude_oil", -2000, true);
            int b =
                    new TablePorts(level, second)
                            .fluid(Direction.DOWN, "chera:crude_oil", -2000, true);
            check(
                    a > 0 && b > 0 && a + b == limit,
                    "Field allowance " + limit + " mB, received " + a + " + " + b);
            long remaining = first.feStored() + second.feStored();
            Plant.tick(first, level);
            Plant.tick(second, level);
            check(remaining == first.feStored() + second.feStored(), "Idle pumps drained energy");
            LoggerFactory.getLogger("ChemieraQA")
                    .info(
                            "CHERA-QA PASS oilfield two bores, {} + {} mB, shared cap {} mB",
                            a,
                            b,
                            limit);
        } finally {
            for (BlockPos at : cleanup) {
                if (level.getBlockEntity(at) instanceof ProcessNode node) node.clearContent();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        helper.succeed();
    }
}
