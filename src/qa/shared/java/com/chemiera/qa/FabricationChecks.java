package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.Instruments;
import com.chemiera.chera.machine.ProcessNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.LoggerFactory;

/** Exercises real interactions, menu inventory, fluid ports and power loss inside a test world. */
final class FabricationChecks {
    private FabricationChecks() {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Fab: " + message);
    }

    private static void load(TablePorts ports, String key, ItemStack... sources) {
        var p = Catalog.process(key);
        var n = ports.node();
        check(n.selectProcess(key), "unknown recipe " + key);
        int i = 0;
        for (var part : p.itemsIn()) {
            var stack = Chemiera.stack(part.id(), part.amount());
            for (var source : sources) {
                if (!Chemiera.itemId(source).equals(part.id())) continue;
                check(source.getCount() >= part.amount(), "previous lot short for " + key);
                stack = source.split(part.amount());
                break;
            }
            check(n.canPlaceItem(i, stack), "rejected " + part.id());
            n.setItem(i++, stack);
        }
        for (var part : p.fluidsIn())
            check(
                    ports.fluid(Direction.UP, part.id(), part.amount(), true) == part.amount(),
                    "fluid " + part.id());
        n.receive(200000);
    }

    private static void use(ProcessNode node, ServerPlayer player, String held, int times) {
        var at = node.getBlockPos();
        player.setPos(at.getX() + .5, at.getY(), at.getZ() - 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, Chemiera.stack(held, 1));
        for (int i = 0; i < times; i++)
            check(Instruments.interact(node, player, InteractionHand.MAIN_HAND), "use " + held);
    }

    private static boolean has(ServerPlayer player, String item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i).is(Chemiera.item(item))) return true;
        return false;
    }

    static void start(GameTestHelper t) {
        var level = t.getLevel();
        BlockPos pad = t.absolutePos(new BlockPos(1, 4, 1));
        while (Math.floorMod(pad.asLong() + level.getGameTime(), 5) != 0) pad = pad.east();
        var ports = MachineChecks.place(level, pad, "electronic_workbench");
        var n = ports.node();
        var operator = Ports.operator(level);
        String red = "electronic_workbench_redstone";
        load(ports, red);
        MachineChecks.advance(ports, 42);
        check(n.getItem(6).isEmpty() && n.feStored() == 200000, "automatic first board");
        use(n, operator, "soldering_iron", 3);
        MachineChecks.advance(ports, 42);
        check(n.getItem(6).isEmpty(), "short solder");
        use(n, operator, "soldering_iron", 1);
        MachineChecks.advance(ports, 42);
        check(n.removeItem(6, 1).is(Chemiera.item("mhera:advanced_circuit")), "first solder");
        check(ports.number("Designs") == 1, "lost saved design");
        use(n, operator, "minecraft:paper", 1);
        check(has(operator, "drawing_redstone"), "missing paper copy");
        load(ports, red);
        use(n, operator, "soldering_iron", 1);
        MachineChecks.advance(ports, 42);
        check(n.removeItem(6, 1).is(Chemiera.item("mhera:advanced_circuit")), "repeat solder");
        load(ports, "prototype_power");
        use(n, operator, "soldering_iron", 4);
        MachineChecks.advance(ports, 82);
        check(n.removeItem(6, 1).is(Chemiera.item("power_prototype")), "missing power prototype");
        var slicer = MachineChecks.place(level, pad, "crystal_slicer");
        load(slicer, "grow_silicon");
        use(slicer.node(), operator, "power_prototype", 1);
        check(!has(operator, "power_design"), "validation on idle machine");
        MachineChecks.advance(slicer, 2);
        use(slicer.node(), operator, "power_prototype", 1);
        check(has(operator, "power_design"), "operating validation");
        var solder = MachineChecks.place(level, pad, "soldering_machine");
        load(solder, "soldering_machine_redstone");
        MachineChecks.advance(solder, 62);
        check(solder.node().getItem(6).isEmpty(), "missing drawing accepted");
        use(solder.node(), operator, "drawing_redstone", 1);
        MachineChecks.advance(solder, 62);
        check(
                solder.node().removeItem(6, 1).is(Chemiera.item("mhera:advanced_circuit")),
                "imported design");
        level.removeBlock(pad, false);
        cleanroom(t);
    }

    private static ItemStack controlBoard(
            GameTestHelper t, BlockPos pad, ServerPlayer player, String element) {
        var level = t.getLevel();
        var crystal = MachineChecks.place(level, pad, "crystal_slicer");
        load(crystal, "grow_" + element);
        MachineChecks.advance(crystal, 160);
        var wafer = crystal.node().removeItem(6, 1);
        check(wafer.is(Chemiera.item(element + "_wafer")), "wafer " + element);
        var discrete = MachineChecks.place(level, pad, "discrete_fabricator");
        load(discrete, "devices_" + element, wafer);
        MachineChecks.advance(discrete, 120);
        var transistors = discrete.node().removeItem(6, 2);
        check(
                wafer.isEmpty()
                        && transistors.getCount() == 2
                        && discrete.node().getItem(7).is(Chemiera.item("diode")),
                "discrete parts " + element);
        var bench = MachineChecks.place(level, pad, "electronic_workbench");
        load(
                bench,
                "electronic_workbench_" + (element.equals("silicon") ? "si" : "ge") + "_control",
                transistors);
        use(bench.node(), player, "soldering_iron", 4);
        MachineChecks.advance(bench, 40);
        var result = bench.node().removeItem(6, 1);
        check(
                transistors.isEmpty() && result.is(Chemiera.item("transistor_board")),
                "control board " + element);
        level.removeBlock(pad, false);
        return result;
    }

    private static void upgrades(GameTestHelper t, BlockPos origin, ProcessNode dicer) {
        var level = t.getLevel();
        var player = Ports.operator(level);
        var master = MachineChecks.place(level, origin.offset(6, 1, 1), "electronic_workbench");
        var where = origin.offset(6, 0, 1);
        int made = 0;
        for (String element : new String[] {"germanium", "silicon"}) {
            var control = controlBoard(t, where, player, element);
            var die = dicer.removeItem(6, 1);
            var packaging = MachineChecks.place(level, where, "chip_packager");
            load(packaging, "package_power", die);
            MachineChecks.advance(packaging, 90);
            var chip = packaging.node().removeItem(6, 1);
            check(die.isEmpty() && chip.is(Chemiera.item("power_chip")), "external packaging");
            load(master, "electronic_workbench_integrated", control, chip);
            use(master.node(), player, "soldering_iron", made == 0 ? 4 : 1);
            // After the first batch the same physical bench polls once every five ticks.
            if (made > 0) {
                var saved = master.restore(master.save());
                level.removeBlockEntity(master.node().getBlockPos());
                level.setBlockEntity(saved);
                master = new TablePorts(level, saved);
            }
            MachineChecks.advance(master, 40);
            var board = master.node().removeItem(6, 1);
            check(
                    control.isEmpty()
                            && chip.isEmpty()
                            && board.is(Chemiera.item("integrated_board")),
                    "integrated board " + element);
            var crystal = Chemiera.stack("mhera:lapotron_crystal", 1);
            var mfsu =
                    Recipes.grid(
                            level,
                            crystal.copy(),
                            board,
                            crystal.copy(),
                            crystal.copy(),
                            Chemiera.stack("mhera:mfe", 1),
                            crystal.copy(),
                            crystal.copy(),
                            Chemiera.stack("mhera:advanced_machine", 1),
                            crystal.copy());
            check(mfsu.is(Chemiera.item("mhera:mfsu")) && mfsu.getCount() == 1, "MFSU " + element);
            made++;
        }
        check(made == 2 && dicer.getItem(6).getCount() == 2, "two distinct die allocations");
    }

    private static void cleanroom(GameTestHelper t) {
        var level = t.getLevel();
        BlockPos origin = t.absolutePos(new BlockPos(2, 5, 2));
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                for (int y = 0; y < 4; y++) {
                    if (x > 0 && z > 0 && x < 4 && z < 4 && y != 0 && y != 3) continue;
                    var block = y == 3 && x == 2 && z == 2 ? "clean_filter" : "clean_panel";
                    level.setBlock(
                            origin.offset(x, y, z), Chemiera.block(block).defaultBlockState(), 2);
                }
        BlockPos door = origin.offset(2, 1, 0);
        level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), 2);
        level.setBlock(
                door.above(),
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
                2);
        var controller = MachineChecks.place(level, origin, "cleanroom_controller");
        controller.node().receive(200000);
        var dicer = MachineChecks.place(level, origin.offset(1, 1, 1), "wafer_processor");
        load(dicer, "dice_power");
        dicer.node().preferYield(true);
        var exposure = MachineChecks.place(level, origin.offset(3, 1, 2), "lithographer");
        load(exposure, "expose_power");
        exposure.node().preferYield(true);
        t.runAtTickTime(
                50,
                () ->
                        check(
                                dicer.number("Progress") <= 0 && dicer.node().inputAmount(0) > 0,
                                "dirty room started"));
        t.runAtTickTime(
                113,
                () -> {
                    check(
                            dicer.number("Progress") > 0 && dicer.number("ReservedGrade") == 4,
                            "cleanroom start " + controller.number("Purity"));
                    check(
                            new TablePorts(level, dicer.restore(dicer.save()))
                                            .number("ReservedGrade")
                                    == 4,
                            "grade reload");
                    level.setBlock(
                            door,
                            level.getBlockState(door).setValue(BlockStateProperties.OPEN, true),
                            2);
                });
        long[] progress = new long[1];
        t.runAtTickTime(125, () -> progress[0] = dicer.number("Progress"));
        t.runAtTickTime(
                129,
                () -> {
                    check(
                            progress[0] > 0
                                    && dicer.number("Progress") == progress[0]
                                    && dicer.number("ReservedGrade") == 4
                                    && !dicer.node().getItem(0).isEmpty(),
                            "door did not pause the grade");
                    level.setBlock(
                            door,
                            level.getBlockState(door).setValue(BlockStateProperties.OPEN, false),
                            2);
                });
        t.runAtTickTime(
                182,
                () -> {
                    check(
                            dicer.number("Progress") > progress[0],
                            "recovery "
                                    + dicer.number("Progress")
                                    + "/"
                                    + progress[0]
                                    + " purity "
                                    + controller.number("Purity"));
                    MachineChecks.advance(dicer, 250);
                    MachineChecks.advance(exposure, 210);
                    check(
                            dicer.node().getItem(6).getCount() == 4
                                    && dicer.node().getItem(6).is(Chemiera.item("power_die")),
                            "locked die count");
                    check(
                            exposure.node().getItem(6).is(Chemiera.item("power_pattern"))
                                    && exposure.node().getItem(7).is(Chemiera.item("power_mask")),
                            "mask return");
                    upgrades(t, origin, dicer.node());
                    LoggerFactory.getLogger("chera_qa")
                            .info(
                                    "CHERA-QA PASS electronics soldering, drawing, validation, cleanroom, door, saved grade, returned mask, both discrete routes and two MFSUs");
                });
    }
}
