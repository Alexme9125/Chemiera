package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.machine.Instruments;
import com.chemiera.chera.machine.Plant;
import com.chemiera.chera.machine.ProcessNode;
import com.chemiera.chera.vehicle.RigEntity;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.power.FeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/**
 * Exercises the loaded mod, recipes, ticks, block entities and loader-specific transfer interfaces.
 */
final class NativeChecks {
    private static final int POWER = 65_536, OUTPUT = 6, CATALYST = 12, EXPANSION = 13;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private NativeChecks() {}

    private static void check(GameTestHelper t, boolean ok, String message) {
        if (!ok) t.fail(message);
    }

    private static void pass(GameTestHelper t, String name, String evidence) {
        LoggerFactory.getLogger("ChemieraQA").info("CHERA-QA PASS {} {}", name, evidence);
        t.succeed();
    }

    private static ProcessNode machine(GameTestHelper t, String key, int x) {
        var pos = t.absolutePos(new BlockPos(x, 1, 6));
        var level = t.getLevel();
        check(t, level.setBlock(pos, Chemiera.block(key).defaultBlockState(), 3), "Missing " + key);
        var node = (ProcessNode) level.getBlockEntity(pos);
        check(t, node != null && key.equals(node.machine()), "No controller for " + key);
        check(t, node.receive(POWER) == POWER, "FE rejected by " + key);
        return node;
    }

    private static void insert(GameTestHelper t, ProcessNode node, int slot, ItemStack stack) {
        check(
                t,
                !stack.isEmpty() && node.canPlaceItem(slot, stack) && node.getItem(slot).isEmpty(),
                node.machine() + " rejected " + stack + " in slot " + slot);
        node.setItem(slot, stack);
    }

    private static void feed(GameTestHelper t, ProcessNode node, String id, int amount) {
        id = LegacyMaterials.canonical(id);
        int n = new TablePorts(t.getLevel(), node).fluid(Direction.UP, id, amount, true);
        check(t, n == amount, node.machine() + " filled " + n + " of " + amount + " mB " + id);
    }

    private static void drain(GameTestHelper t, ProcessNode node, String id, int amount) {
        id = LegacyMaterials.canonical(id);
        int n = new TablePorts(t.getLevel(), node).fluid(Direction.DOWN, id, -amount - 1, true);
        check(t, n == amount, node.machine() + " output " + n + " of " + amount + " mB " + id);
    }

    private static void expect(GameTestHelper t, ProcessNode node, int slot, String id, int n) {
        check(
                t,
                node.itemId(slot).equals(id) && node.getItem(slot).getCount() == n,
                node.machine()
                        + " slot "
                        + slot
                        + " expected "
                        + n
                        + " "
                        + id
                        + ", found "
                        + node.getItem(slot));
    }

    static void fertilizer(GameTestHelper t) {
        check(t, Chemiera.eco() == Boolean.getBoolean("chera.qa.eco"), "Ecolera presence mismatch");
        var pad = t.absolutePos(new BlockPos(3, 3, 3));
        t.getLevel().setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
        FabricationChecks.start(t);
        SurvivalChecks.start(t);
        RegistryChecks.run();
        WorldChecks.run(t.getLevel());
        MachineChecks.run(t.getLevel(), pad);
        LegacyChecks.run(t.getLevel(), pad);
        var kiln = machine(t, "pyrolyzer", 6);
        insert(t, kiln, 0, new ItemStack(Items.WHEAT, 4));
        for (int i = 6; i < 10; i++) kiln.setItem(i, new ItemStack(Items.STONE, 64));
        t.runAtTickTime(
                10,
                () -> {
                    expect(t, kiln, 0, "minecraft:wheat", 4);
                    check(t, kiln.feStored() == POWER, "Blocked outputs consumed energy");
                    for (int i = 6; i < 10; i++) kiln.removeItem(i, 64);
                });
        t.runAtTickTime(
                185,
                () -> {
                    check(
                            t,
                            kiln.getItem(0).isEmpty() && kiln.feStored() == POWER - 160 * 24,
                            "Pyrolysis cost mismatch");
                    expect(t, kiln, OUTPUT, "chera:plant_ash", 2);
                    expect(t, kiln, OUTPUT + 1, "minecraft:charcoal", 1);
                    var fertilizer = Recipes.craft(t.getLevel(), kiln.removeItem(OUTPUT, 1));
                    check(
                            t,
                            Chemiera.itemId(fertilizer).equals("mhera:fertilizer")
                                    && fertilizer.getCount() == 3,
                            "Ash and bone meal made " + fertilizer);
                    pass(
                            t,
                            "first_fertilizer",
                            "blocked output, 3840 FE, 2 ash, charcoal and 3 fertilizer");
                });
    }

    static void catalysis(GameTestHelper t) {
        WorkshopChecks.run(t);
        var reactor = machine(t, "catalytic_pool", 6);
        insert(t, reactor, CATALYST, Chemiera.stack("iron_catalyst", 1));
        feed(t, reactor, "chera:nitrogen", 400);
        feed(t, reactor, "mhera:hydrogen", 1200);
        t.runAtTickTime(
                10,
                () -> {
                    check(
                            t,
                            reactor.feStored() == POWER
                                    && reactor.inputAmount(0) + reactor.inputAmount(1) == 1600,
                            "Synthesis began without 3 outlets");
                    insert(
                            t,
                            reactor,
                            EXPANSION,
                            Chemiera.stack("mhera:fluid_tank_expansion_upgrade", 1));
                });
        t.runAtTickTime(
                265,
                () -> {
                    check(t, reactor.feStored() == POWER - 240 * 240, "Ammonia energy mismatch");
                    expect(t, reactor, CATALYST, "chera:iron_catalyst", 1);
                    check(
                            t,
                            reactor.inputAmount(0) + reactor.inputAmount(1) == 0,
                            "Ammonia reactants left behind");
                    drain(t, reactor, "chera:ammonia", 600);
                    drain(t, reactor, "chera:nitrogen", 100);
                    drain(t, reactor, "mhera:hydrogen", 300);
                    pass(
                            t,
                            "catalysis",
                            "tank upgrade, iron catalyst, 600 ammonia + 100 nitrogen + 300 hydrogen");
                });
    }

    static void copper(GameTestHelper t) {
        MiningChecks.run(t);
        var mill = machine(t, "slow_mill", 2);
        var leach = machine(t, "dissolver", 4);
        var refine = machine(t, "catalytic_pool", 6);
        var tail = machine(t, "catalytic_pool", 8);
        var liquor = machine(t, "catalytic_pool", 10);
        insert(t, mill, 0, new ItemStack(Items.RAW_COPPER));
        t.runAtTickTime(
                195,
                () -> {
                    expect(t, mill, OUTPUT, "chera:fine_copper_ore", 1);
                    insert(t, leach, 0, mill.removeItem(OUTPUT, 1));
                    feed(t, leach, "mhera:sulfuric_acid", 600);
                });
        t.runAtTickTime(
                390,
                () -> {
                    expect(t, leach, OUTPUT, "chera:copper_tailings", 1);
                    drain(t, leach, "chera:copper_leachate", 1000);
                    feed(t, refine, "chera:copper_leachate", 1000);
                    feed(t, refine, "mhera:hydrogen", 800);
                    insert(t, refine, CATALYST, Chemiera.stack("copper_catalyst", 1));
                    insert(t, tail, 0, leach.removeItem(OUTPUT, 1));
                    feed(t, tail, "mhera:hydrogen", 250);
                    insert(t, tail, CATALYST, Chemiera.stack("advanced_metal_catalyst", 1));
                });
        t.runAtTickTime(
                605,
                () -> {
                    expect(t, refine, OUTPUT, "minecraft:copper_ingot", 4);
                    drain(t, refine, "chera:copper_mother_liquor", 200);
                    drain(t, refine, "mhera:sulfuric_acid", 300);
                    feed(t, liquor, "chera:copper_mother_liquor", 200);
                    feed(t, liquor, "mhera:hydrogen", 200);
                    insert(t, liquor, CATALYST, Chemiera.stack("iron_catalyst", 1));
                });
        t.runAtTickTime(
                740,
                () -> {
                    expect(t, tail, OUTPUT, "minecraft:copper_ingot", 1);
                    expect(t, tail, OUTPUT + 1, "chera:spent_tailings", 1);
                    expect(t, liquor, OUTPUT, "minecraft:copper_ingot", 1);
                    drain(t, liquor, "mhera:sulfuric_acid", 80);
                    check(
                            t,
                            mill.getItem(0).isEmpty()
                                    && leach.getItem(0).isEmpty()
                                    && tail.getItem(0).isEmpty(),
                            "A copper input was not consumed");
                    pass(t, "copper", "1 raw copper, 4 + 1 + 1 ingots, 380 mB acid returned");
                });
    }

    static void assembly(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        var node = machine(t, "distillation_tower", 6);
        var pos = node.getBlockPos();
        var operator = Ports.operator(level);
        operator.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 2.5);
        operator.setItemInHand(HAND, Chemiera.stack("assembler", 1));
        operator.getInventory().setItem(1, Chemiera.stack("tower_segment", 4));
        operator.getInventory().setItem(2, Chemiera.stack("condenser", 1));
        level.setBlock(pos.above(2), Blocks.GLASS.defaultBlockState(), 3);
        check(t, Instruments.interact(node, operator, HAND), "No assembler interaction");
        check(
                t,
                Plant.factor(node, level) == 0
                        && level.getBlockState(pos.above(2)).is(Blocks.GLASS)
                        && operator.getInventory().getItem(1).getCount() == 3,
                "Assembly ignored an obstruction");
        level.removeBlock(pos.above(2), false);
        Instruments.interact(node, operator, HAND);
        check(
                t,
                Plant.factor(node, level) == 1
                        && operator.getInventory().getItem(1).isEmpty()
                        && operator.getInventory().getItem(2).isEmpty(),
                "Assembly did not resume or consumed wrong materials");
        node.setItem(OUTPUT, new ItemStack(Items.GOLD_INGOT, 7));
        check(t, level.destroyBlock(pos, true), "Tower cannot be broken");
        int inventory = 0, casing = 0;
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1))) {
            if (drop.getItem().is(Items.GOLD_INGOT)) inventory += drop.getItem().getCount();
            if (drop.getItem().is(Chemiera.item("distillation_tower")))
                casing += drop.getItem().getCount();
        }
        check(
                t,
                inventory == 7 && casing == 1,
                "Unexpected tower drops " + inventory + " + " + casing);
        pass(
                t,
                "assembly",
                "obstruction, resume, 4 segments + condenser, controller and contents recovered once");
    }

    private static void deploy(GameTestHelper t, ServerPlayer driver, String id, BlockPos tile) {
        driver.setItemInHand(HAND, Chemiera.stack(id, 1));
        var hit = new BlockHitResult(Vec3.atCenterOf(tile), Direction.UP, tile, false);
        var held = driver.getItemInHand(HAND);
        var status = held.getItem().useOn(new UseOnContext(driver, HAND, hit));
        check(
                t,
                driver.getItemInHand(HAND).isEmpty(),
                "Cannot deploy "
                        + id
                        + " "
                        + status
                        + ", floor "
                        + t.getLevel().getBlockState(tile)
                        + ", body "
                        + t.getLevel().getBlockState(tile.above()));
    }

    static void earthworks(GameTestHelper t) {
        var level = t.getLevel();
        var driver = Ports.driver(t);
        // The GameTest block and template origin differ by one layer between loaders.
        // Reset a raised yard explicitly so each vehicle has a guaranteed clear footprint.
        var tile = t.absolutePos(new BlockPos(6, 2, 5));
        for (int x = -5; x <= 5; ++x) {
            for (int z = -4; z <= 6; ++z) {
                level.setBlock(tile.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                for (int h = 1; h <= 4; ++h)
                    level.setBlock(tile.offset(x, h, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        driver.setPos(tile.getX() + .5, tile.getY() + 1, tile.getZ() - 2.5);
        driver.setYRot(0);
        deploy(t, driver, "tunnel_borer", tile.offset(-4, 0, 0));
        deploy(t, driver, "excavator", tile.offset(4, 0, 0));
        deploy(t, driver, "bulldozer", tile.offset(4, 0, 5));
        deploy(t, driver, "road_roller", tile);
        var fleet = level.getEntitiesOfClass(RigEntity.class, new AABB(tile).inflate(6));
        check(t, fleet.size() == 4, "Expected 4 construction vehicles, found " + fleet.size());
        var roller = level.getEntitiesOfClass(RigEntity.class, new AABB(tile).inflate(1.5)).get(0);
        driver.setItemInHand(HAND, Chemiera.stack("diesel_bucket", 1));
        Ports.use(roller, driver);
        check(t, driver.getItemInHand(HAND).is(Items.BUCKET), "No spent bucket returned");
        driver.setItemInHand(HAND, ItemStack.EMPTY);
        Ports.use(roller, driver);
        check(t, roller.getFirstPassenger() == driver, "Driver did not board");
        EarthworksRange.prepare(t, tile);
        t.runAtTickTime(5, () -> RigEntity.receive(driver, roller.getId(), 16 | 256));
        t.runAtTickTime(
                13,
                () -> {
                    var road = tile.south(2);
                    for (int x = -1; x <= 1; x++)
                        check(
                                t,
                                level.getBlockState(road.offset(x, 0, 0)).is(Blocks.DIRT_PATH),
                                "Compaction failed at " + x);
                    RigEntity.receive(driver, roller.getId(), 1);
                });
        t.runAtTickTime(
                17,
                () -> {
                    check(t, roller.getZ() > tile.getZ() + .5, "No forward motion");
                    driver.stopRiding();
                    RigEntity.receive(driver, roller.getId(), 1 | 16);
                    check(t, !roller.isVehicle(), "Dismount failed");
                });
        t.runAtTickTime(
                45,
                () -> {
                    check(t, roller.getZ() < tile.getZ() + 1.1, "Vehicle continued after dismount");
                    driver.setItemInHand(HAND, Chemiera.stack("drive_conversion_kit", 1));
                    Ports.use(roller, driver);
                    check(t, !driver.getItemInHand(HAND).isEmpty(), "Conversion destroyed fuel");
                    driver.setItemInHand(HAND, Chemiera.stack("mhera:fluid_cell", 1));
                    Ports.use(roller, driver);
                    var fuel = CellPlatform.contents(driver.getItemInHand(HAND));
                    check(
                            t,
                            "chera:diesel".equals(fuel.id())
                                    && fuel.amount() > 980
                                    && fuel.amount() < 1000,
                            "Fuel recovery failed: " + fuel);
                    driver.setItemInHand(HAND, Chemiera.stack("drive_conversion_kit", 1));
                    Ports.use(roller, driver);
                    check(
                            t,
                            driver.getItemInHand(HAND).isEmpty(),
                            "Conversion after fuel recovery failed");
                    var battery = Chemiera.stack("drive_battery", 1);
                    check(
                            t,
                            FeItems.charge(battery, 4096) == 4096
                                    && FeItems.stored(battery) == 4096,
                            "Drive battery rejected FE");
                    driver.setItemInHand(HAND, battery);
                    Ports.use(roller, driver);
                    check(
                            t,
                            !roller.isVehicle()
                                    && !driver.getItemInHand(HAND).isEmpty()
                                    && FeItems.stored(driver.getItemInHand(HAND)) == 0,
                            "Electric drive rejected a charged battery");
                    pass(
                            t,
                            "earthworks",
                            "4 vehicles, 3 lanes, driver interlock, recovered "
                                    + fuel.amount()
                                    + " mB, electric conversion and 4096 FE transfer");
                });
    }
}
