package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.Machines;
import com.chemiera.chera.machine.ProcessBlock;
import com.chemiera.chera.machine.ProcessNode;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccess.Channel;
import com.machinera.mhera.access.MachineAccess.Mode;
import com.machinera.mhera.logistics.CellPlatform;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/**
 * Isolated one-position integration checks. The world contains a real controller and native ports.
 */
public final class MachineChecks {
    private MachineChecks() {}

    /** Exercises both the native network and a full pause, save, reload and completion cycle. */
    public static void run(ServerLevel level, BlockPos origin) {
        for (int i = 0; i < 5 && !level.getBlockState(origin).isAir(); i++) origin = origin.above();
        require(level.getBlockState(origin).isAir(), "QA pad position must be empty");
        try {
            ores(level, origin);
            ports(level, origin);
            reload(level, origin);
            containers(level, origin);
            LoggerFactory.getLogger("chera_qa")
                    .info(
                            "CHERA-QA PASS machine_ports six faces, masking, FE pause, NBT, probability, buckets, cells and menu");
        } finally {
            if (level.getBlockEntity(origin) instanceof ProcessNode machine) machine.clearContent();
            level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    static TablePorts place(ServerLevel level, BlockPos pos, String id) {
        level.setBlock(pos, Chemiera.block(id).defaultBlockState(), 3);
        return new TablePorts(level, (ProcessNode) level.getBlockEntity(pos));
    }

    static void advance(TablePorts ports, int ticks) {
        var node = ports.node();
        var ticker =
                ((ProcessBlock) node.getBlockState().getBlock())
                        .getTicker(ports.level(), node.getBlockState(), Machines.entity());
        require(ticker != null, "missing server ticker");
        for (int i = 0; i < ticks; i++)
            ticker.tick(ports.level(), node.getBlockPos(), node.getBlockState(), node);
    }

    private static void ores(ServerLevel level, BlockPos origin) {
        var player = Ports.operator(level);
        var pick =
                new net.minecraft.world.item.ItemStack(
                        net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        var silk = pick.copy();
        Ports.silkTouch(level, silk);
        int count = 0;
        for (var entry : Catalog.entries()) {
            if (!entry.id().startsWith("deepslate_")) continue;
            String base = entry.id().substring("deepslate_".length());
            var state = Chemiera.block(entry.id()).defaultBlockState();
            for (var tool : java.util.List.of(pick, silk)) {
                var drops =
                        net.minecraft.world.level.block.Block.getDrops(
                                state, level, origin, null, player, tool);
                require(
                        drops.size() == 1
                                && drops.get(0).getCount() == 1
                                && drops.get(0).is(Chemiera.item(tool == silk ? entry.id() : base)),
                        "mining drops for " + entry.id());
            }
            count++;
        }
        require(count == 12, "missing ore pairs");
        var ports = place(level, origin, "slow_mill");
        var node = ports.node();
        var batch = Catalog.process("spodumene_milling");
        var stack = Chemiera.stack("deepslate_spodumene", 1);
        require(node.canPlaceItem(0, stack), "deep ore insertion");
        node.setItem(0, stack);
        node.receive(batch.fe() * batch.ticks());
        advance(ports, batch.ticks());
        require(
                node.getItem(0).isEmpty()
                        && node.getItem(6).is(Chemiera.item("spodumene_concentrate"))
                        && node.getItem(6).getCount() == 1
                        && node.feStored() == 0,
                "deep ore milling balance");
        node.clearContent();
        LoggerFactory.getLogger("ChemieraQA")
                .info("CHERA-QA PASS ore_drops 12 regular and Silk Touch pairs, direct milling");
    }

    private static void ports(ServerLevel level, BlockPos origin) {
        var ports = place(level, origin, "catalytic_pool");
        var node = ports.node();
        var batch = Catalog.process("ammonia_synthesis");
        node.setItem(13, Chemiera.stack("mhera:fluid_tank_expansion_upgrade", 1));
        String gas = "mhera:hydrogen";
        for (var face : Direction.values()) {
            long before = node.feStored();
            int held = node.inputAmount(0);
            require(
                    ports.power(face, 40, false) == 40 && node.feStored() == before,
                    "FE simulation " + face);
            require(
                    ports.fluid(face, gas, 200, false) == 200 && node.inputAmount(0) == held,
                    "gas simulation " + face);
            require(
                    ports.catalyst(face, batch.catalyst(), false) && node.getItem(12).isEmpty(),
                    "item simulation " + face);
            require(
                    ports.power(face, 40, true) == 40 && node.feStored() == before + 40,
                    "FE receipt " + face);
            require(
                    ports.fluid(face, gas, 200, true) == 200 && node.inputAmount(0) == held + 200,
                    "gas receipt " + face);
            require(ports.fluid(face, gas, -1, true) == 0, "raw fluid escaped " + face);
        }
        require(
                MachineAccess.set(node, Channel.ENERGY, 0, Mode.BLOCKED.ordinal()),
                "energy masking");
        require(
                ports.power(Direction.UP, 10, false) == 0
                        && ports.fluid(Direction.UP, gas, 50, false) == 50,
                "FE mask independence");
        require(MachineAccess.set(node, Channel.FLUID, 0, Mode.BLOCKED.ordinal()), "fluid masking");
        require(ports.fluid(Direction.UP, gas, 50, false) == 0, "blocked inlet");
        require(ports.catalyst(Direction.UP, batch.catalyst(), true), "isolated item channel");
        require(ports.fluid(Direction.DOWN, "chera:nitrogen", 400, true) == 400, "nitrogen fill");
        advance(ports, 8);
        require(
                ports.number("Progress") == 1
                        && node.feStored() == 0
                        && node.inputAmount(0) == 1200,
                "unexpected consumption during outage");
        int cost = (batch.ticks() - 1) * batch.fe();
        require(ports.power(Direction.DOWN, cost, true) == cost, "power restoration");
        advance(ports, batch.ticks() - 1);
        require(
                node.feStored() == 0 && node.inputAmount(0) == 0 && node.inputAmount(1) == 0,
                "FE and inlet balance");
        for (var output : batch.fluidsOut()) {
            require(
                    ports.fluid(Direction.DOWN, output.id(), -8000, false) == output.amount(),
                    "outlet simulation " + output.id());
            require(
                    ports.fluid(Direction.DOWN, output.id(), -8000, true) == output.amount(),
                    "outlet balance " + output.id());
        }
        require(node.itemId(12).equals(batch.catalyst()), "permanent catalyst was consumed");
        node.clearContent();
    }

    private static void reload(ServerLevel level, BlockPos origin) {
        var ports = place(level, origin, "filter");
        var batch = Catalog.process("gallium_separation");
        var feed = batch.fluidsIn().get(0);
        var trace = batch.itemsOut().get(0);
        require(
                trace.guaranteedAmount() == 0
                        && trace.maximumAmount() == 1
                        && trace.chance() == 1250
                        && trace.bonus() == 0,
                "gallium must remain optional");
        var product = batch.fluidsOut().get(0);
        require(
                ports.fluid(Direction.NORTH, feed.id(), feed.amount(), true) == feed.amount(),
                "filter input");
        require(
                ports.power(Direction.SOUTH, batch.fe() * 3, true) == batch.fe() * 3,
                "filter power");
        advance(ports, 9);
        require(ports.number("Progress") == 3, "filter pause");
        long seed = ports.number("Seed");
        var restored = ports.restore(ports.save());
        require(
                restored != null && restored.inputAmount(0) == feed.amount(),
                "saved filter inventory");
        level.removeBlockEntity(origin);
        level.setBlockEntity(restored);
        var resumed = new TablePorts(level, restored);
        require(
                resumed.number("Seed") == seed && resumed.number("Progress") == 3,
                "saved chance roll changed");
        int cost = (batch.ticks() - 3) * batch.fe();
        require(resumed.power(Direction.NORTH, cost, true) == cost, "filter resume");
        advance(resumed, batch.ticks() - 4);
        require(
                restored.getItem(6).isEmpty() && restored.inputAmount(0) == feed.amount(),
                "early result after reload");
        advance(resumed, 1);
        int amount = new Random(seed).nextInt(10000) < trace.chance() ? trace.amount() : 0;
        require(
                restored.getItem(6).getCount() == amount && restored.feStored() == 0,
                "trace yield changed after reload");
        require(
                restored.inputAmount(0) == 0
                        && resumed.fluid(Direction.SOUTH, product.id(), -8000, true)
                                == product.amount(),
                "filter balance");
    }

    /** Verify the two independent byproduct rolls against a real, saved catalytic pool. */
    static void recovery(GameTestHelper helper) {
        var level = helper.getLevel();
        // advance() exercises many machine ticks within a single server tick. Pick one
        // of the five in-bounds heights polled by an idle controller this tick, so that
        // removing a blockage really restarts it even while world time is unchanged.
        var base = helper.absolutePos(new BlockPos(3, 2, 3));
        var pad = base.above(Math.floorMod(-level.getGameTime() - base.asLong(), 5));
        for (String name : new String[] {"cobalt_precipitation", "pgm_recovery"}) {
            try {
                checkBonus(level, pad, name);
            } finally {
                if (level.getBlockEntity(pad) instanceof ProcessNode n) n.clearContent();
                level.setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        LoggerFactory.getLogger("chera_qa")
                .info(
                        "CHERA-QA PASS recovery both byproducts reserve two items, survive full outputs and reload, and commit once");
        helper.succeed();
    }

    private static void checkBonus(ServerLevel level, BlockPos pad, String name) {
        var batch = Catalog.process(name);
        var item = batch.itemsOut().get(0);
        boolean cobalt = name.equals("cobalt_precipitation");
        require(
                item.guaranteedAmount() == 1
                        && item.maximumAmount() == 2
                        && item.bonusChance() == (cobalt ? 1250 : 625),
                name + " invalid fixed and bonus output");
        var ports = place(level, pad, batch.machine());
        var node = ports.node();
        for (var in : batch.itemsIn()) node.setItem(0, Chemiera.stack(in.id(), in.amount()));
        for (var in : batch.fluidsIn()) {
            require(
                    ports.fluid(Direction.UP, in.id(), in.amount(), true) == in.amount(),
                    name + " missing fluid " + in.id());
        }
        int energy = batch.ticks() * batch.fe();
        require(ports.power(Direction.NORTH, energy, true) == energy, name + " missing FE");
        // Three unavailable lanes, except for the second product's exact reservation.
        node.setItem(6, Chemiera.stack(item.id(), 63));
        for (int slot = 7; slot < 10; slot++)
            node.setItem(slot, Chemiera.stack("minecraft:stone", 64));
        if (!cobalt) node.setItem(7, Chemiera.stack("chera:spent_tailings", 63));
        advance(ports, 4);
        // No work is scheduled, so Progress is absent. The loader probes return
        // zero or -1 for an absent numeric tag, depending on the game version.
        require(
                node.feStored() == energy && ports.number("Progress") <= 0,
                name + " accepted room for the guaranteed item only");
        node.removeItem(6, 1);
        advance(ports, batch.ticks() - 1);
        require(
                node.feStored() == batch.fe(),
                name
                        + " did not reach final tick, FE="
                        + node.feStored()
                        + ", progress="
                        + ports.number("Progress"));
        // A backend or map editor could fill an output while the batch is in progress.
        node.setItem(6, Chemiera.stack(item.id(), 63));
        long seed = ports.number("Seed");
        advance(ports, 3);
        require(
                node.feStored() == batch.fe()
                        && ports.number("Seed") == seed
                        && ports.number("Progress") == batch.ticks() - 1,
                name + " spent FE or changed roll while blocked");
        require(
                node.inputAmount(0) == batch.fluidsIn().get(0).amount(),
                name + " consumed fluid before commit");
        if (!cobalt) require(node.getItem(0).getCount() == 1, "premature cake debit");
        var restored = ports.restore(ports.save());
        level.removeBlockEntity(pad);
        level.setBlockEntity(restored);
        var resumed = new TablePorts(level, restored);
        require(
                resumed.number("Seed") == seed && resumed.number("Progress") == batch.ticks() - 1,
                name + " changed batch on reload");
        restored.removeItem(6, 1);
        advance(resumed, 1);
        int count = 63 + (new Random(seed).nextInt(10000) < item.bonusChance() ? 1 : 0);
        require(
                restored.feStored() == 0
                        && restored.getItem(6).getCount() == count
                        && restored.itemId(6).equals(item.id())
                        && restored.inputAmount(0) == 0
                        && restored.inputAmount(1) == 0
                        && restored.getItem(0).isEmpty(),
                name + " incorrect material or energy balance after reload");
        if (cobalt) {
            var liquid = batch.fluidsOut().get(0);
            require(
                    resumed.fluid(Direction.DOWN, liquid.id(), -8000, true) == liquid.amount(),
                    "missing cobalt mother liquor byproduct");
        } else {
            require(restored.getItem(7).getCount() == 64, "gangue output was not committed");
        }
        require(resumed.power(Direction.UP, energy, true) == energy, name + " refill");
        advance(resumed, batch.ticks());
        require(
                restored.feStored() == energy && restored.getItem(6).getCount() == count,
                name + " repeated byproduct without another input");
    }

    private static void containers(ServerLevel level, BlockPos pos) {
        var machine = place(level, pos, "catalytic_pool").node();
        var operator = Ports.operator(level);
        operator.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 2);
        roundtrip(
                operator,
                machine,
                "minecraft:water",
                "minecraft:bucket",
                "minecraft:water_bucket",
                1000);
        roundtrip(
                operator,
                machine,
                "minecraft:water",
                "mhera:empty_cell",
                "mhera:basic_water_cell",
                1000);
        roundtrip(
                operator,
                machine,
                "mhera:hydrogen",
                "mhera:fluid_cell",
                "mhera:hydrogen_cell",
                1000);
        roundtrip(
                operator,
                machine,
                "chera:nitrogen",
                "minecraft:bucket",
                "chera:nitrogen_bucket",
                1000);
        roundtrip(
                operator,
                machine,
                "chera:nitrogen",
                "mhera:fluid_cell",
                "chera:nitrogen_cell",
                1000);
        roundtrip(operator, machine, "chera:nitrogen", "mhera:fluid_cell", "mhera:fluid_cell", 125);
        menu(operator, machine);
    }

    private static void menu(ServerPlayer player, ProcessNode machine) {
        var previous = player.containerMenu;
        var menu = machine.createMenu(1, player.getInventory(), player);
        player.containerMenu = menu;
        try {
            require(
                    menu.getSlot(12).isActive() && !menu.getSlot(4).isActive(),
                    "catalyst and locked tray slots");
            require(
                    menu.clickMenuButton(player, 9) && !menu.getSlot(12).isActive(),
                    "cannot browse recipes");
            require(
                    menu.clickMenuButton(player, 11) && menu.clickMenuButton(player, 40),
                    "cannot select a recipe on page two");
            require(
                    menu.getSlot(12).isActive() && menu.clickMenuButton(player, 1),
                    "cannot restore automatic selection");
            menu.setCarried(Chemiera.stack("chera:nitrogen_bucket", 1));
            require(
                    menu.clickMenuButton(player, 20) && machine.inputAmount(0) == 1000,
                    "bucket pour in GUI");
            require(
                    Chemiera.itemId(menu.getCarried()).equals("minecraft:bucket"),
                    "no empty bucket in GUI");
            require(
                    menu.clickMenuButton(player, 20) && machine.inputAmount(0) == 0,
                    "bucket return in GUI");
            require(
                    Chemiera.itemId(menu.getCarried()).equals("chera:nitrogen_bucket"),
                    "lost returned fluid in GUI");
        } finally {
            player.containerMenu = previous;
        }
    }

    private static void roundtrip(
            ServerPlayer player,
            ProcessNode machine,
            String medium,
            String shell,
            String full,
            int volume) {
        var hand = InteractionHand.MAIN_HAND;
        machine.fillOutput(medium, volume);
        player.setItemInHand(hand, Chemiera.stack(shell, 1));
        require(
                machine.exchangeHeldFluid(player, hand, Direction.DOWN),
                "cannot fill " + shell + " with " + medium);
        var filled = player.getItemInHand(hand);
        require(Chemiera.itemId(filled).equals(full), "expected " + full + ", got " + filled);
        if (shell.endsWith("_cell")) {
            var contents = CellPlatform.contents(filled);
            require(
                    contents.id().equals(medium) && contents.amount() == volume,
                    "wrong fluid cell contents " + contents);
        }
        require(machine.exchangeHeldFluid(player, hand, Direction.UP), "cannot empty " + full);
        require(
                Chemiera.itemId(player.getItemInHand(hand)).equals(shell),
                "missing empty shell " + shell);
        require(
                machine.inputId(0).equals(medium) && machine.inputAmount(0) == volume,
                "wrong fluid amount for " + medium);
        machine.drainInput(0, volume);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Chemiera machine QA: " + message);
    }
}
