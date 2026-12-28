package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.Instruments;
import com.chemiera.chera.machine.MachineRules;
import com.chemiera.chera.machine.ProcessNode;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/** Native profile, port, selection and reload checks in one isolated world cell. */
public final class MachineRuleChecks {
    private static final String FRAME = "catalytic_pool", ASSAY = "fieldwork:assay_station";
    private static final String OWNER = "machine_probe", CUSTOM = OWNER + ":fractionator";

    private MachineRuleChecks() {}

    /** Runs after the fieldwork pack is loaded, without ending the caller's test. */
    public static void run(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(10, 3, 7));
        while (!level.getBlockState(pos).isAir()
                && pos.getY() < test.absolutePos(new BlockPos(10, 7, 7)).getY()) pos = pos.above();
        check(level.getBlockState(pos).isAir(), "occupied test location");
        var player = Ports.operator(level);
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 2);
        try {
            var table = MachineChecks.place(level, pos, FRAME);
            testAssay(player, table);
            testChanges(player, table);
            testTanks(player, new TablePorts(level, (ProcessNode) level.getBlockEntity(pos)));
            LoggerFactory.getLogger("chera_qa")
                    .info(
                            "CHERA-QA PASS machine_rules fieldwork circuit, layout, automation, suspended batch, reload and slot recovery");
        } finally {
            if (level.getBlockEntity(pos) instanceof ProcessNode node) node.clearContent();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            withdraw();
        }
    }

    private static void testAssay(ServerPlayer player, TablePorts table) {
        var node = table.node();
        check(!node.configureMachine(player, ASSAY), "programmed without a circuit");
        player.setItemInHand(
                InteractionHand.MAIN_HAND, Chemiera.stack("mhera:advanced_circuit", 1));
        var before = node.createMenu(3, player.getInventory(), player);
        check(table.layout(Direction.DOWN, 13, 6), "initial pool capabilities");
        int limit = Gameplay.current().machines().size() + 1;
        for (int i = 0; i < limit && !ASSAY.equals(node.machine()); i++)
            check(
                    Instruments.interact(node, player, InteractionHand.MAIN_HAND),
                    "circuit interaction");
        check(
                node.machine().equals(ASSAY) && !before.stillValid(player),
                "profile did not invalidate old menu");
        check(table.layout(Direction.DOWN, 6, 2), "stale capability after circuit");
        check(
                !player.getMainHandItem().isEmpty()
                        && MachineRules.icon(ASSAY).equals("minecraft:spyglass"),
                "profile icon or circuit");
        var menu = node.createMenu(4, player.getInventory(), player);
        check(
                menu.getSlot(1).isActive()
                        && !menu.getSlot(2).isActive()
                        && menu.getSlot(8).isActive()
                        && !menu.getSlot(9).isActive()
                        && menu.getSlot(12).isActive()
                        && !menu.getSlot(13).isActive()
                        && !menu.getSlot(14).isActive(),
                "wrong item slots");
        check(node.selectProcess("fieldwork:assay_sand"), "fieldwork recipe");
        var face = Direction.DOWN;
        check(
                node.canPlaceItemThroughFace(0, new ItemStack(Items.SAND), face)
                        && !node.canPlaceItemThroughFace(2, new ItemStack(Items.SAND), face),
                "masked input");
        node.setItem(0, new ItemStack(Items.SAND, 2));
        node.setItem(1, new ItemStack(Items.DIRT));
        check(!node.configureMachine(player, FRAME), "swapped a loaded machine");
        check(table.catalyst(face, "minecraft:flint", true), "independent catalyst port");
        check(
                table.fluid(face, "minecraft:water", 1000, true) == 1000
                        && table.power(face, 1280, true) == 1280,
                "fieldwork feed");
        MachineChecks.advance(table, 80);
        check(
                node.itemId(6).equals("minecraft:clay_ball")
                        && node.itemId(7).equals("minecraft:gravel")
                        && node.itemId(12).equals("minecraft:flint")
                        && node.feStored() == 0
                        && node.inputAmount(0) == 0
                        && table.fluid(face, "minecraft:water", -1000, true) == 750,
                "fieldwork products");
        node.clearContent();
    }

    private static void install(boolean small) {
        Gameplay.configure(
                OWNER,
                (rules, recipes) -> {
                    rules.set(
                            "machines",
                            CUSTOM,
                            Map.of(
                                    "input_items",
                                    small ? 1 : 6,
                                    "input_fluids",
                                    small ? 0 : 4,
                                    "output_items",
                                    small ? 1 : 6,
                                    "output_fluids",
                                    small ? 0 : 4,
                                    "controls",
                                    true));
                    recipes.add(
                            new Process(
                                    "sort",
                                    CUSTOM,
                                    List.of(new Part("minecraft:gravel", 1, 10000)),
                                    List.of(),
                                    List.of(new Part("minecraft:flint", 1, 10000)),
                                    List.of(),
                                    "",
                                    10,
                                    8,
                                    0,
                                    0,
                                    "mineral",
                                    "",
                                    "",
                                    false));
                });
    }

    private static void withdraw() {
        Gameplay.configure(OWNER, (rules, recipes) -> {});
    }

    private static void testChanges(ServerPlayer player, TablePorts table) {
        install(false);
        var node = table.node();
        check(
                node.configureMachine(player, CUSTOM) && node.selectProcess(OWNER + ":sort"),
                "Java profile unavailable");
        check(table.layout(Direction.DOWN, 12, 8), "old port widths after adding a Java profile");
        var sample = new ItemStack(Items.GRAVEL);
        check(node.canPlaceItem(5, sample) && !node.canPlaceItem(12, sample), "sixth plain slot");
        node.setItem(5, sample);
        node.receive(80);
        var active = replace(table);
        MachineChecks.advance(active, 2);
        long seed = active.number("Seed");
        check(active.number("Progress") == 2 && active.node().feStored() == 64, "in-flight save");
        withdraw();
        MachineChecks.advance(active, 10);
        check(
                active.node().recoveringProfile()
                        && active.node().feStored() == 64
                        && active.node().getItem(5).is(Items.GRAVEL)
                        && active.number("Progress") == 2,
                "missing profile");
        var parked = replace(active);
        check(
                parked.node().recoveringProfile()
                        && parked.number("Seed") == seed
                        && !parked.node().canPlaceItem(0, sample),
                "parked save");
        install(false);
        MachineChecks.advance(parked, 8);
        var resumed = parked.node();
        check(
                !resumed.recoveringProfile()
                        && resumed.feStored() == 0
                        && resumed.getItem(5).isEmpty()
                        && resumed.getItem(6).is(Items.FLINT),
                "profile did not resume original work");
        resumed.setItem(11, new ItemStack(Items.APPLE));
        install(true);
        check(
                resumed.recoveringProfile() && resumed.machineLayout().outputItems() == 6,
                "occupied slot was hidden");
        var recovery = resumed.createMenu(5, player.getInventory(), player);
        check(
                recovery.getSlot(11).isActive()
                        && recovery.getSlot(11).mayPickup(player)
                        && !recovery.getSlot(0).mayPlace(sample),
                "recovery controls");
        check(
                resumed.removeItem(11, 1).is(Items.APPLE)
                        && !resumed.recoveringProfile()
                        && resumed.machineLayout().outputItems() == 1
                        && !recovery.stillValid(player),
                "shrinking after extraction");
        check(parked.layout(Direction.DOWN, 2, 0), "stale fluid capability after shrinking");
        resumed.clearContent();
        check(
                resumed.configureMachine(player, FRAME) && resumed.machine().equals(FRAME),
                "return to pool");
        check(parked.layout(Direction.DOWN, 13, 6), "pool capabilities not restored");
    }

    private static void testTanks(ServerPlayer player, TablePorts table) {
        var gases = List.of("minecraft:water", "minecraft:lava", "mhera:oxygen", "mhera:hydrogen");
        Gameplay.configure(
                OWNER,
                (rules, recipes) -> {
                    rules.set(
                            "machines",
                            CUSTOM,
                            Map.of("input_fluids", 4, "output_items", 1, "expandable", true));
                    recipes.add(
                            new Process(
                                    "tanks",
                                    CUSTOM,
                                    List.of(),
                                    gases.stream().map(id -> new Part(id, 250, 10000)).toList(),
                                    List.of(new Part("minecraft:ice", 1, 10000)),
                                    List.of(),
                                    "",
                                    4,
                                    8,
                                    0,
                                    0,
                                    "mineral",
                                    "",
                                    "",
                                    false));
                });
        var node = table.node();
        check(
                node.configureMachine(player, CUSTOM) && node.selectProcess(OWNER + ":tanks"),
                "tank profile");
        var face = Direction.DOWN;
        check(table.layout(face, 1, 4), "fluid-only input");
        for (int i = 0; i < 2; i++)
            check(table.fluid(face, gases.get(i), 250, true) == 250, "base tank");
        check(table.fluid(face, gases.get(2), 250, true) == 0, "upgrade bypass");
        node.setItem(13, Chemiera.stack("mhera:fluid_tank_expansion_upgrade", 1));
        for (int i = 2; i < 4; i++)
            check(table.fluid(face, gases.get(i), 250, true) == 250, "extra tank");
        node.drainInput(2, 250);
        var menu = node.createMenu(7, player.getInventory(), player);
        check(
                !menu.getSlot(13).mayPickup(player) && !menu.getSlot(14).isActive(),
                "fourth tank did not lock expansion");
        withdraw();
        check(
                node.recoveringProfile() && table.fluid(face, gases.get(3), 250, true) == 0,
                "retired profile accepted fluid");
        var restored = replace(table);
        check(
                restored.node().recoveringProfile()
                        && restored.node().inputAmount(3) == 250
                        && restored.node().inputId(3).equals(gases.get(3)),
                "fourth tank lost in recovery");
    }

    private static TablePorts replace(TablePorts table) {
        var clone = table.restore(table.save());
        table.level().removeBlockEntity(table.node().getBlockPos());
        table.level().setBlockEntity(clone);
        return new TablePorts(table.level(), clone);
    }

    private static void check(boolean valid, String issue) {
        if (!valid) throw new IllegalStateException("Machine profile test: " + issue);
    }
}
