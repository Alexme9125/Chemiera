package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.vehicle.RigEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.LoggerFactory;

/** Additional lanes in the road-roller yard. Each driver uses the production input path. */
final class EarthworksRange {
    private static final int WORK = 16, FILL = 256;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private EarthworksRange() {}

    private record Crew(ServerPlayer driver, RigEntity vehicle) {
        void press(int keys) {
            RigEntity.receive(driver, vehicle.getId(), keys);
        }
    }

    private static Crew aboard(GameTestHelper t, BlockPos tile) {
        var level = t.getLevel();
        var driver = Ports.driver(t);
        driver.setPos(tile.getX() + .5, tile.getY() + 1, tile.getZ() - 1.8);
        driver.setYRot(0);
        driver.setXRot(0);
        var nearby = level.getEntitiesOfClass(RigEntity.class, new AABB(tile).inflate(1.2));
        if (nearby.size() != 1) t.fail("Ambiguous vehicle at " + tile);
        var vehicle = nearby.get(0);
        driver.setItemInHand(HAND, Chemiera.stack("biodiesel_bucket", 1));
        Ports.use(vehicle, driver);
        if (!driver.getItemInHand(HAND).is(Items.BUCKET)) t.fail("Biodiesel not accepted");
        driver.setItemInHand(HAND, ItemStack.EMPTY);
        Ports.use(vehicle, driver);
        if (vehicle.getFirstPassenger() != driver) t.fail("Cannot board " + vehicle.getType());
        return new Crew(driver, vehicle);
    }

    static void prepare(GameTestHelper t, BlockPos tile) {
        var level = t.getLevel();
        var bore = aboard(t, tile.offset(-4, 0, 0));
        var dig = aboard(t, tile.offset(4, 0, 0));
        var grade = aboard(t, tile.offset(4, 0, 5));
        var wall = tile.offset(-4, 1, 2);
        var near = tile.offset(4, 3, 2);
        var trench = tile.offset(4, 0, 7);
        for (int x = -1; x <= 1; ++x) {
            for (int h = 0; h < 3; ++h)
                level.setBlock(wall.offset(x, h, 0), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(trench.offset(x, -1, 0), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(trench.offset(x, 0, 0), Blocks.STONE.defaultBlockState(), 3);
            for (int h = 1; h <= 2; ++h)
                level.setBlock(trench.offset(x, h, 0), Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(wall.above(), Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(near, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(near.south(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(trench, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(trench.above(), Blocks.DIRT.defaultBlockState(), 3);
        t.runAtTickTime(
                5,
                () -> {
                    bore.press(WORK);
                    dig.press(WORK);
                    grade.press(WORK | FILL);
                });
        t.runAtTickTime(
                10,
                () -> {
                    if (!level.getBlockState(near).isAir()
                            || !level.getBlockState(near.south()).is(Blocks.STONE))
                        t.fail("Excavator must only remove the nearest surface");
                    if (!level.getBlockState(trench).is(Blocks.DIRT)
                            || !level.getBlockState(trench.above()).isAir())
                        t.fail("Dozer must reuse blade spoil to fill the hole");
                    for (int x = -1; x <= 1; ++x)
                        for (int h = 0; h < 3; ++h)
                            if (level.getBlockState(wall.offset(x, h, 0)).isAir())
                                t.fail("Borer damaged a protected section");
                    if (!level.getBlockState(wall.above()).is(Blocks.CHEST))
                        t.fail("Chest was damaged");
                    bore.press(0);
                    dig.press(0);
                    grade.press(0);
                    level.setBlock(wall.above(), Blocks.STONE.defaultBlockState(), 3);
                });
        for (int tick = 11; tick <= 36; tick += 5) t.runAtTickTime(tick, () -> bore.press(WORK));
        t.runAtTickTime(
                41,
                () -> {
                    for (int x = -1; x <= 1; ++x)
                        for (int h = 0; h < 3; ++h)
                            if (!level.getBlockState(wall.offset(x, h, 0)).isAir())
                                t.fail("Incomplete 3x3 TBM cut at " + x + ", " + h);
                    bore.driver().stopRiding();
                    dig.driver().stopRiding();
                    grade.driver().stopRiding();
                    LoggerFactory.getLogger("ChemieraQA")
                            .info(
                                    "CHERA-QA PASS earthworks_range chest interlock, 3x3 bore, occluded dig, reuse spoil");
                });
    }
}
