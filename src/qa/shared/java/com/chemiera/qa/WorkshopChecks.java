package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.Instruments;
import com.chemiera.chera.machine.ProcessNode;
import com.machinera.mhera.power.WorldPowerPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.LoggerFactory;

/** Separately wired production cells. The radio link has no cargo transport. */
final class WorkshopChecks {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private static final int FE = 65_536;
    private final GameTestHelper test;
    private final ServerPlayer operator;

    private WorkshopChecks(GameTestHelper test) {
        this.test = test;
        operator = Ports.operator(test.getLevel());
    }

    static void run(GameTestHelper test) {
        var checks = new WorkshopChecks(test);
        checks.linkedProduction();
        checks.unpolledDelivery();
        checks.changeover();
        checks.assembly();
        checks.distribution();
        checks.dieAccounting();
        checks.ecolera();
    }

    private void check(boolean ok, String detail) {
        if (!ok) test.fail("Workshop: " + detail);
    }

    private void block(String name, int x, int z) {
        var pos = test.absolutePos(new BlockPos(x, 1, z));
        check(test.getLevel().setBlock(pos, Chemiera.block(name).defaultBlockState(), 3), name);
    }

    private TablePorts machine(String name, int x, int z) {
        var ports =
                MachineChecks.place(test.getLevel(), test.absolutePos(new BlockPos(x, 1, z)), name);
        check(ports.node().receive(FE) == FE, "no power in " + name);
        return ports;
    }

    private void approach(ProcessNode machine) {
        BlockPos pos = machine.getBlockPos();
        operator.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
    }

    private void use(TablePorts port) {
        approach(port.node());
        check(
                Instruments.interact(port.node(), operator, HAND),
                "card or drawing interaction failed");
    }

    private void bind(TablePorts controller, TablePorts target) {
        operator.setItemInHand(HAND, Chemiera.stack("dispatch_card", 1));
        use(controller);
        use(target);
    }

    private void press(TablePorts ports, int... buttons) {
        var node = ports.node();
        approach(node);
        var previous = operator.containerMenu;
        var menu = node.createMenu(3, operator.getInventory(), operator);
        operator.containerMenu = menu;
        try {
            for (int button : buttons)
                check(menu.clickMenuButton(operator, button), node.machine() + " button " + button);
        } finally {
            operator.containerMenu = previous;
        }
    }

    private void linkedProduction() {
        var buyer = machine("workshop_controller", 1, 3);
        block("signal_wire", 2, 3);
        block("signal_wire", 2, 2);
        block("wireless_terminal", 1, 2);
        var filter = machine("filter", 3, 3);
        var valve = machine("metering_valve", 3, 2);
        var station = machine("service_station", 4, 3);
        var vendor = machine("workshop_controller", 6, 2);
        block("wireless_terminal", 6, 1);
        block("signal_wire", 7, 2);
        var vat = machine("dissolver", 8, 2);
        String water = "minecraft:water",
                old = "chera:phosphate_slurry",
                slurry = "chera:ash_slurry";
        check(station.fluid(Direction.DOWN, water, 1000, true) == 1000, "service water inlet");
        press(station, 28);
        check(filter.fluid(Direction.UP, old, 50, true) == 50, "residual dose setup");
        check(filter.node().selectProcess("ash_filtration"), "filtration program missing");
        check(vat.node().selectProcess("ash_leaching"), "vat program missing");
        vat.node().setItem(0, Chemiera.stack("plant_ash", 4));
        check(vat.fluid(Direction.UP, water, 1000, true) == 1000, "vat water input");
        bind(buyer, filter);
        bind(buyer, valve);
        bind(vendor, vat);
        bind(buyer, vendor);
        check(buyer.number("SupplyCount") == 1, "supplier link not persisted");
        press(valve, 28, 28);
        press(buyer, 32);
        test.runAtTickTime(
                48,
                () -> {
                    check(
                            valve.fluid(Direction.DOWN, old, -100, false) == 50,
                            "return valve lost residue");
                    check(
                            filter.node().inputAmount(0) == 0 && filter.node().feStored() == FE,
                            "premature restart");
                    check(
                            vat.number("Progress") > 0 && buyer.number("SupplyOpen0") == 500,
                            "upstream order");
                });
        test.runAtTickTime(
                132,
                () -> {
                    check(
                            vat.node().getItem(0).getCount() == 2
                                    && vat.node().inputAmount(0) == 500,
                            "duplicate wireless order");
                    check(filter.node().inputAmount(0) == 0, "radio transported material");
                    int delivered = vat.fluid(Direction.DOWN, slurry, -8000, true);
                    check(delivered == 500, "physical upstream output");
                    check(
                            valve.fluid(Direction.UP, slurry, delivered + 200, true) == 700,
                            "metering valve inlet");
                });
        test.runAtTickTime(
                146,
                () -> {
                    check(filter.node().inputAmount(0) == 0, "changed fluid before return cleared");
                    check(
                            filter.fluid(Direction.UP, slurry, 1, false) == 0,
                            "direct pipe bypassed changeover");
                    check(
                            valve.fluid(Direction.DOWN, old, -100, true) == 50,
                            "could not reclaim old liquid");
                });
        test.runAtTickTime(
                175,
                () -> {
                    check(filter.node().inputAmount(0) == 500, "batch did not receive its dose");
                    check(
                            filter.fluid(Direction.UP, slurry, 1, false) == 0,
                            "direct pipe overdosed a reserved batch");
                });
        test.runAtTickTime(
                254,
                () -> {
                    check(
                            filter.node().getItem(6).getCount() == 1
                                    && filter.node().inputAmount(0) == 0,
                            "single complete filter batch");
                    check(
                            filter.fluid(Direction.DOWN, "chera:potash_liquor", -8000, true) == 450,
                            "filter liquid balance");
                    check(
                            valve.node().inputAmount(0) == 200 && buyer.number("SupplyOpen0") == 0,
                            "exact dose or arrival accounting");
                    check(
                            station.node().inputAmount(0) < 1000 && station.node().feStored() < FE,
                            "industrial water service not consumed");
                    check(
                            vat.node().getItem(0).getCount() == 2
                                    && buyer.number("ControlRemaining") == 0,
                            "idle controllers repeated a completed order");
                    LoggerFactory.getLogger("ChemieraQA")
                            .info(
                                    "CHERA-QA PASS workshop radio order, 50 mB return, 500 mB dose, utility water, drawing gates and FE caps");
                });
    }

    private void unpolledDelivery() {
        var buyer = machine("workshop_controller", 1, 10);
        var filter = machine("filter", 2, 10);
        var vendor = machine("workshop_controller", 4, 10);
        var vat = machine("dissolver", 5, 10);
        block("wireless_terminal", 1, 9);
        block("wireless_terminal", 4, 9);
        String slurry = "chera:ash_slurry";
        check(filter.node().selectProcess("ash_filtration"), "missing ash filter");
        check(vat.node().selectProcess("ash_leaching"), "missing ash leaching");
        vat.node().setItem(0, Chemiera.stack("plant_ash", 2));
        check(vat.fluid(Direction.UP, "minecraft:water", 500, true) == 500, "water");
        bind(buyer, filter);
        bind(vendor, vat);
        press(buyer, 37);
        check(buyer.number("ControlLiquid") == 1, "failed to select guaranteed liquid output");
        bind(buyer, vendor);
        press(buyer, 28, 28, 28, 28, 28, 28, 32);
        test.runAtTickTime(
                132,
                () -> {
                    check(buyer.number("SupplyOpen0") == 500, "missing delivery order");
                    check(
                            vat.fluid(Direction.DOWN, slurry, -500, true) == 500,
                            "no physical delivery");
                    check(
                            filter.fluid(Direction.UP, slurry, 500, true) == 500,
                            "direct feed rejected");
                    check(buyer.node().spend((int) buyer.node().feStored()), "controller outage");
                });
        test.runAtTickTime(
                228,
                () -> {
                    check(
                            buyer.number("SupplyOpen0") == 500
                                    && filter.number("ControlFinished") == 450
                                    && filter.number("ControlUsed") == 1
                                    && filter.node().inputAmount(0) == 0,
                            "missed delivery not retained on worker");
                    buyer.node().receive(FE);
                });
        test.runAtTickTime(
                252,
                () -> {
                    check(
                            buyer.number("ControlRemaining") == 0
                                    && buyer.number("SupplyOpen0") == 0
                                    && filter.number("ControlFinished") == 0,
                            "unobserved delivery left in transit");
                    check(
                            filter.fluid(Direction.DOWN, "chera:potash_liquor", -500, true) == 450,
                            "ordered liquor missing");
                });
    }

    private void changeover() {
        var controller = machine("workshop_controller", 7, 11);
        var filter = machine("filter", 8, 11);
        var first = machine("metering_valve", 8, 10);
        var next = machine("metering_valve", 8, 12);
        block("signal_wire", 7, 10);
        block("signal_wire", 7, 12);
        String phosphate = "chera:phosphate_slurry", gypsum = "chera:gypsum_slurry";
        check(filter.node().selectProcess("phosphate_filtration"), "phosphate recipe");
        bind(controller, filter);
        bind(controller, first);
        bind(controller, next);
        press(first, 28, 28);
        press(next, 28, 28);
        check(first.fluid(Direction.UP, phosphate, 800, true) == 800, "phosphate valve");
        check(next.fluid(Direction.UP, gypsum, 220, true) == 220, "standby gypsum valve");
        press(controller, 37, 28, 28, 28, 28, 28, 32);
        test.runAtTickTime(
                120,
                () -> {
                    check(
                            first.node().inputAmount(0) == 200 && next.node().inputAmount(0) == 220,
                            "stock moved before changeover");
                    check(
                            filter.fluid(Direction.DOWN, "minecraft:water", -500, true) == 500,
                            "first liquid product");
                    check(
                            filter.node().removeItem(6, 2).getCount() == 2,
                            "first filter cake missing");
                    check(filter.node().selectProcess("gypsum_filtration"), "gypsum recipe");
                    bind(controller, filter);
                    check(controller.number("ControlCount") == 2, "liquid product did not match");
                    press(controller, 28, 28, 28, 28, 32);
                });
        test.runAtTickTime(
                152,
                () -> {
                    check(
                            first.node().inputAmount(0) == 0
                                    && next.node().inputAmount(0) == 220
                                    && filter.node().inputAmount(0) == 0,
                            "return did not hold the next valve");
                    check(
                            first.fluid(Direction.UP, phosphate, 1, false) == 0,
                            "old liquid refilled");
                    check(
                            first.fluid(Direction.DOWN, phosphate, -500, true) == 200,
                            "lost valve residue");
                });
        test.runAtTickTime(
                252,
                () -> {
                    check(
                            controller.number("ControlRemaining") == 0
                                    && next.node().inputAmount(0) == 70
                                    && filter.fluid(Direction.DOWN, "minecraft:water", -500, true)
                                            == 100,
                            "alternate recipe did not finish");
                });
    }

    private void assembly() {
        var controller = machine("workshop_controller", 6, 8);
        block("signal_wire", 7, 8);
        var assembler = machine("smart_assembler", 8, 8);
        ProcessNode device = assembler.node();
        for (String drawing : new String[] {"redstone", "silicon"}) {
            check(device.selectProcess("smart_assembler_" + drawing), "missing drawing route");
            bind(controller, assembler);
        }
        check(controller.number("ControlCount") == 2, "second approved route was lost");
        operator.setItemInHand(HAND, Chemiera.stack("drawing_redstone", 1));
        use(assembler);
        loadBoard(device, "smart_assembler_redstone");
        var cable = test.absolutePos(new BlockPos(7, 2, 8));
        var level = test.getLevel();
        var meter = MachineChecks.place(level, device.getBlockPos().above(), "field_meter");
        meter.node().receive(FE);
        press(meter, 28, 28, 28, 28, 28, 30);
        level.setBlock(cable, Chemiera.block("signal_wire").defaultBlockState(), 3);
        bind(controller, meter);
        press(controller, 36, 29, 32);
        test.runAtTickTime(
                26,
                () -> {
                    check(
                            device.feStored() == FE && controller.number("MeterCount") == 1,
                            "low charge interlock");
                    level.removeBlock(cable, false);
                    device.receive(200000);
                });
        test.runAtTickTime(
                55,
                () -> {
                    check(
                            device.feStored() == FE + 200000,
                            "disconnected meter released the order");
                    level.setBlock(cable, Chemiera.block("signal_wire").defaultBlockState(), 3);
                });
        test.runAtTickTime(
                110,
                () -> {
                    check(device.getItem(6).getCount() == 1, "redstone board run");
                    loadBoard(device, "smart_assembler_silicon");
                });
        test.runAtTickTime(
                153,
                () -> {
                    check(
                            device.getItem(6).getCount() == 1
                                    && device.feStored() == FE + 200000 - 24 * 96,
                            "permitted recipe bypassed drawing check");
                    operator.setItemInHand(HAND, Chemiera.stack("drawing_silicon", 1));
                    use(assembler);
                });
        test.runAtTickTime(
                219,
                () -> {
                    check(
                            device.itemId(6).equals("mhera:advanced_circuit")
                                    && device.getItem(6).getCount() == 3,
                            "smart assembler did not select the supplied drawing");
                    check(
                            controller.number("ControlRemaining") == 0
                                    && device.feStored() == FE + 200000 - 48 * 96,
                            "whole batch overproduction was counted twice");
                });
    }

    private void loadBoard(ProcessNode device, String id) {
        check(device.selectProcess(id), "cannot select " + id);
        int slot = 0;
        for (var part : Catalog.process(id).itemsIn()) {
            var stack = Chemiera.stack(part.id(), part.amount());
            check(
                    device.getItem(slot).isEmpty() && device.canPlaceItem(slot, stack),
                    "board component");
            device.setItem(slot++, stack);
        }
    }

    private void dieAccounting() {
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(2, 4, 2));
        for (int x = 0; x < 5; ++x) {
            for (int z = 0; z < 5; ++z) {
                for (int y = 0; y < 4; ++y) {
                    if (x > 0 && z > 0 && x < 4 && z < 4 && y != 0 && y != 3) continue;
                    String name = y == 3 && x == 2 && z == 2 ? "clean_filter" : "clean_panel";
                    level.setBlock(
                            origin.offset(x, y, z), Chemiera.block(name).defaultBlockState(), 2);
                }
            }
        }
        var door = origin.offset(2, 1, 0);
        level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), 2);
        level.setBlock(
                door.above(),
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
                2);
        var room = MachineChecks.place(level, origin, "cleanroom_controller");
        room.node().receive(FE);
        var dicer = MachineChecks.place(level, origin.offset(1, 1, 2), "wafer_processor");
        dicer.node().receive(FE);
        check(dicer.node().selectProcess("dice_power"), "dicing program missing");
        dicer.node().setItem(0, Chemiera.stack("power_pattern", 1));
        for (var part : Catalog.process("dice_power").fluidsIn())
            check(
                    dicer.fluid(Direction.UP, part.id(), part.amount(), true) == part.amount(),
                    "dicer inlet");
        level.setBlock(
                origin.offset(2, 1, 2), Chemiera.block("signal_wire").defaultBlockState(), 2);
        var controller = MachineChecks.place(level, origin.offset(3, 1, 2), "workshop_controller");
        controller.node().receive(FE);
        bind(controller, dicer);
        press(controller, 29, 29, 29, 32);
        test.runAtTickTime(
                38,
                () ->
                        check(
                                dicer.number("Progress") <= 0
                                        && controller.number("ControlRemaining") == 4,
                                "dirty room promised nominal yield"));
        test.runAtTickTime(
                90,
                () -> {
                    check(
                            dicer.number("ReservedGrade") == 2,
                            "delivery order did not lock two good dies");
                    MachineChecks.advance(dicer, 250);
                    check(
                            dicer.node().getItem(6).getCount() == 2
                                    && dicer.number("ControlFinished") == 2,
                            "order receipt used nominal die yield");
                });
        test.runAtTickTime(
                128,
                () ->
                        check(
                                controller.number("ControlRemaining") == 2,
                                "two good dies incorrectly discharged a four-die order"));
    }

    private void ecolera() {
        if (!Chemiera.eco()) return;
        var resources = test.getLevel().getServer().getResourceManager();
        String root = "ecera:ecera_gas_fuels/chera_";
        boolean methane = resources.getResource(Chemiera.id(root + "methane.json")).isPresent();
        boolean syngas = resources.getResource(Chemiera.id(root + "syngas.json")).isPresent();
        if (!methane && !syngas) {
            LoggerFactory.getLogger("ChemieraQA")
                    .info(
                            "CHERA-QA SKIP gas_link Ecolera has no bundled Chemiera fuel definitions");
            return;
        }
        check(methane && syngas, "incomplete Ecolera fuel pack");
        gas("methane", 1);
        gas("syngas", 10);
        test.runAtTickTime(
                246,
                () ->
                        LoggerFactory.getLogger("ChemieraQA")
                                .info(
                                        "CHERA-QA PASS gas_link both gases fired the furnace and powered isolated generators"));
    }

    private AbstractContainerMenu gasMenu(BlockPos pos) {
        operator.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
        var machine = test.getLevel().getBlockEntity(pos);
        check(machine instanceof MenuProvider, "missing Ecolera gas machine");
        return ((MenuProvider) machine).createMenu(4, operator.getInventory(), operator);
    }

    private void gas(String id, int x) {
        block("ecera:gas_generator", x, 6);
        block("ecera:gas_furnace", x, 5);
        var pos = test.absolutePos(new BlockPos(x, 1, 6));
        var generator = gasMenu(pos);
        var furnace = gasMenu(test.absolutePos(new BlockPos(x, 1, 5)));
        var bucket = Chemiera.stack(id + "_bucket", 1);
        check(
                generator.getSlot(0).mayPlace(bucket) && furnace.getSlot(2).mayPlace(bucket),
                "fuel rejected by Ecolera " + id);
        generator.getSlot(0).set(bucket.copy());
        furnace.getSlot(2).set(bucket);
        furnace.getSlot(0).set(new ItemStack(Items.SAND));
        test.runAtTickTime(
                id.equals("methane") ? 236 : 237,
                () -> {
                    long fe = ((WorldPowerPort) test.getLevel().getBlockEntity(pos)).feStored();
                    check(
                            id.equals("methane") ? fe == 40_000 : fe > 28_000 && fe < 32_000,
                            "wrong generator output " + id + " " + fe);
                    check(
                            generator.getSlot(1).getItem().is(Items.BUCKET)
                                    && furnace.getSlot(3).getItem().is(Items.BUCKET),
                            "fuel container loss " + id);
                    check(
                            furnace.getSlot(1).getItem().is(Items.GLASS),
                            "gas furnace did not smelt " + id);
                    try {
                        check(
                                Integer.valueOf(950)
                                        .equals(
                                                furnace.getClass()
                                                        .getMethod("gasMb")
                                                        .invoke(furnace)),
                                "unexpected gas furnace consumption " + id);
                    } catch (ReflectiveOperationException failure) {
                        throw new AssertionError("Cannot read Ecolera furnace gauge", failure);
                    }
                });
    }

    private void distribution() {
        var cabinet = machine("power_cabinet", 2, 8);
        check(cabinet.node().spend(FE - 800), "initial branch test charge");
        test.runAtTickTime(
                22,
                () -> {
                    check(
                            cabinet.node().faceLimit(Direction.NORTH, false) == 800
                                    && cabinet.node().faceLimit(Direction.EAST, false) == 0,
                            "initial priority");
                    press(cabinet, 29);
                });
        test.runAtTickTime(
                33,
                () ->
                        check(
                                cabinet.node().faceLimit(Direction.EAST, false) == 800
                                        && cabinet.node().faceLimit(Direction.NORTH, false) == 0,
                                "branch priority did not change"));
    }
}
