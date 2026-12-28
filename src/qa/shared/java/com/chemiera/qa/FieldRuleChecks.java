package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.OilField;
import com.chemiera.chera.machine.FieldRules;
import com.chemiera.chera.machine.ProcessNode;
import com.chemiera.chera.vehicle.RigEntity;
import com.chemiera.chera.vehicle.VehicleWork;
import com.machinera.mhera.logistics.CellPlatform;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/**
 * Runs synchronously while the fieldwork pack is active. No gameplay edits or timers survive it.
 */
final class FieldRuleChecks {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private static final String PASS = "fieldwork:brine";

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Fieldwork: " + message);
    }

    static void run(GameTestHelper t) {
        check(Boolean.getBoolean("chera.qa.run"), "Dedicated QA world required");
        var state = Gameplay.current();
        FieldRules.validate(state);
        var vehicle = state.vehicles().get("chera:bulldozer");
        var method = state.recovery().get(PASS);
        check(
                vehicle != null
                        && vehicle.radius() == 2
                        && vehicle.workFe() == 450
                        && vehicle.interval() == 3
                        && vehicle.speed() == .15,
                "Dozer override missing");
        check(
                method != null
                        && method.count() == 2
                        && method.amount() == 500
                        && method.fePerTick() == 32
                        && method.ticks() == 20
                        && method.percent() == 25,
                "Recovery pass missing");
        for (var kind : new String[] {"item", "fluid"}) {
            boolean rejected = false;
            try {
                FieldRules.validate(
                        Gameplay.decode(
                                Map.of(
                                        "recovery/fieldwork:unknown",
                                        Map.of(kind, "chera:missing_fieldwork_material"))));
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            check(rejected, "Accepted unregistered " + kind);
        }
        ServerLevel level = t.getLevel();
        BlockPos tile = t.absolutePos(new BlockPos(6, 14, 6));
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                for (int h = 0; h <= 4; h++) {
                    var at = tile.offset(x, h, z);
                    check(
                            level.hasChunkAt(at) && level.getBlockState(at).isAir(),
                            "Test column blocked at " + at);
                }
        try {
            recovery(level, tile, tile.east());
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    level.setBlock(tile.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            vehicle(t, tile);
        } finally {
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    for (int h = 0; h <= 4; h++) {
                        var at = tile.offset(x, h, z);
                        if (level.getBlockEntity(at) instanceof ProcessNode pump)
                            pump.clearContent();
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
        }
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS fieldwork two pumps, 640 FE, 2 clay + 500 mB, one 25% refill, dozer 5-wide, disable, guard veto, 3 ticks, 7 mB");
    }

    private static ProcessNode pump(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Chemiera.block("pumpjack").defaultBlockState(), 3);
        var pump = (ProcessNode) level.getBlockEntity(pos);
        for (int i = 0; i < 2; i++) {
            var clay = new ItemStack(Items.CLAY_BALL);
            check(pump.canPlaceItem(i, clay), "Pump rejected a recovery item");
            pump.setItem(i, clay);
        }
        var ports = new TablePorts(level, pump);
        check(
                ports.fluid(Direction.UP, "minecraft:water", 500, true) == 500,
                "Pump rejected input fluid");
        return pump;
    }

    private static void recovery(ServerLevel level, BlockPos a, BlockPos b) {
        var first = pump(level, a);
        var second = pump(level, b);
        // Use a separate already-drained field. The oilfield case independently drills real wells.
        var field = new OilField(1_000_000, 0, 7, 600_000);
        check(!field.depleted(), "Existing exhausted field ignored the new pass");
        first.receive(31);
        second.receive(640);
        check(
                !FieldRules.treat(first, field) && first.feStored() == 31,
                "Insufficient power spent");
        first.receive(609);
        for (int i = 0; i < 19; i++) {
            check(!FieldRules.treat(first, field), "Recovery committed before the last tick");
            check(
                    !FieldRules.treat(second, field) && second.feStored() == 640,
                    "Competing pump spent FE");
        }
        check(
                first.feStored() == 32
                        && first.inputAmount(0) == 500
                        && !first.getItem(1).isEmpty(),
                "Inputs consumed before completion");
        var tag = new TablePorts(level, first);
        var restored = tag.restore(tag.save());
        check(
                restored.aux[2] == 19 && restored.aux[3] == first.aux[3] && restored.aux[4] == 4,
                "Unfinished treatment did not survive pump serialization");
        check(FieldRules.treat(first, field), "Recovery did not commit");
        check(
                first.feStored() == 0 && first.isEmpty() && first.inputAmount(0) == 0,
                "Incorrect completion debit");
        check(field.remaining() == 250_000 && field.spent(PASS), "Incorrect treatment yield");
        long tick = level.getGameTime();
        while (field.remaining() > 0) field.take(tick += 20, Integer.MAX_VALUE);
        check(
                field.depleted()
                        && !FieldRules.treat(second, field)
                        && second.feStored() == 640
                        && second.inputAmount(0) == 500,
                "Second well replayed a spent pass");
        second.clearContent();
        level.removeBlock(a, false);
        level.removeBlock(b, false);
    }

    private static void press(RigEntity vehicle, ServerPlayer player, int keys) {
        RigEntity.receive(player, vehicle.getId(), keys);
        vehicle.tick();
    }

    private static void vehicle(GameTestHelper t, BlockPos tile) {
        var level = t.getLevel();
        var player = Ports.driver(t);
        player.setPos(tile.getX() + .5, tile.getY() + 1, tile.getZ() - 2.5);
        player.setYRot(0);
        player.setItemInHand(HAND, Chemiera.stack("bulldozer", 1));
        var hit = new BlockHitResult(Vec3.atCenterOf(tile), Direction.UP, tile, false);
        var parked =
                Gameplay.decode(Map.of("vehicles/chera:bulldozer", Map.of("disabled", "true")));
        Gameplay.checking(
                parked,
                () -> {
                    player.getItemInHand(HAND).getItem().useOn(new UseOnContext(player, HAND, hit));
                    check(!player.getItemInHand(HAND).isEmpty(), "Disabled dozer deployed");
                    return null;
                });
        player.getItemInHand(HAND).getItem().useOn(new UseOnContext(player, HAND, hit));
        check(player.getItemInHand(HAND).isEmpty(), "Cannot deploy bulldozer");
        var rigs = level.getEntitiesOfClass(RigEntity.class, new AABB(tile).inflate(1.5));
        check(rigs.size() == 1, "No unique test bulldozer");
        var rig = rigs.get(0);
        try {
            rig.tick();
            rig.tick();
            player.setItemInHand(HAND, Chemiera.stack("biodiesel_bucket", 1));
            Ports.use(rig, player);
            check(player.getItemInHand(HAND).is(Items.BUCKET), "Cannot refuel");
            player.setItemInHand(HAND, ItemStack.EMPTY);
            Ports.use(rig, player);
            check(rig.getFirstPassenger() == player, "Cannot board");
            var right = tile.offset(2, 1, 2);
            var left = tile.offset(-2, 1, 2);
            level.setBlock(right, Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(left, Blocks.DIRT.defaultBlockState(), 3);
            Gameplay.checking(
                    parked,
                    () -> {
                        press(rig, player, 16);
                        check(
                                level.getBlockState(right).is(Blocks.DIRT)
                                        && level.getBlockState(left).is(Blocks.DIRT),
                                "Disabled dozer worked");
                        return null;
                    });
            var vetoes = new AtomicInteger();
            try (var guard =
                    VehicleWork.register(
                            "chera_qa:protected_lane",
                            attempt -> {
                                if (!attempt.entity().equals(rig.getUUID())) return true;
                                check(
                                        attempt.driver().equals(player.getUUID())
                                                && attempt.action() == VehicleWork.Action.DIG,
                                        "Incorrect work context");
                                vetoes.incrementAndGet();
                                return false;
                            })) {
                press(rig, player, 16);
                check(
                        vetoes.get() == 1
                                && level.getBlockState(right).is(Blocks.DIRT)
                                && level.getBlockState(left).is(Blocks.DIRT),
                        "Vehicle guard failed");
            }
            press(rig, player, 0);
            press(rig, player, 16);
            check(
                    level.getBlockState(right).isAir() && level.getBlockState(left).is(Blocks.DIRT),
                    "Wrong sweep or number of edits");
            press(rig, player, 16);
            press(rig, player, 16);
            check(level.getBlockState(left).is(Blocks.DIRT), "Interval too short");
            press(rig, player, 16);
            check(level.getBlockState(left).isAir(), "Interval too long");
            player.stopRiding();
            player.setItemInHand(HAND, Chemiera.stack("mhera:fluid_cell", 1));
            Ports.use(rig, player);
            check(
                    CellPlatform.contents(player.getItemInHand(HAND)).amount() == 993,
                    "Expected 900 FE of work to cost seven mB of biodiesel");
        } finally {
            if (player.getVehicle() == rig) player.stopRiding();
            rig.discard();
        }
    }
}
