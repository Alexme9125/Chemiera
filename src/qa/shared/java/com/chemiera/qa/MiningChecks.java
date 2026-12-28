package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.DeepDeposit;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.machine.Instruments;
import com.chemiera.chera.machine.ProcessNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

/** Native mine, trial acceptance and remote construction checks on the copper test pad. */
final class MiningChecks {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private MiningChecks() {}

    private static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException("Mine QA: " + why);
    }

    private static void approach(ServerPlayer player, ProcessNode node) {
        var at = node.getBlockPos();
        player.setPos(at.getX() + .5, at.getY(), at.getZ() - 1.5);
    }

    private static void use(ServerPlayer player, ProcessNode node) {
        approach(player, node);
        require(Instruments.interact(node, player, HAND), "tool interaction on " + node.machine());
    }

    private static void press(ServerPlayer player, ProcessNode node, int... buttons) {
        approach(player, node);
        var previous = player.containerMenu;
        var menu = node.createMenu(17, player.getInventory(), player);
        try {
            player.containerMenu = menu;
            for (int id : buttons) require(menu.clickMenuButton(player, id), "button " + id);
        } finally {
            player.containerMenu = previous;
        }
    }

    static void run(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 4, 3));
        var mine = MachineChecks.place(level, pos, "smart_miner");
        var node = mine.node();
        var operator = Ports.driver(test);
        approach(operator, node);
        level.addNewPlayer(operator);
        try {
            level.setBlock(pos.below(), Blocks.COAL_ORE.defaultBlockState(), 3);
            level.setBlock(pos.above(), Blocks.BARREL.defaultBlockState(), 3);
            var barrel = (Container) level.getBlockEntity(pos.above());
            node.receive(200000);
            operator.setItemInHand(HAND, Chemiera.stack("mine_probe", 1));
            use(operator, node);
            node.setItem(1, Chemiera.stack("mine_dispatch_card", 1));
            node.setItem(2, new ItemStack(Items.COAL));
            node.setItem(5, new ItemStack(Items.COAL));
            press(operator, node, 44, 44, 44);
            barrel.setItem(3, Chemiera.stack("dispatch_card", 1));
            MachineChecks.advance(mine, 50);
            require(node.feStored() == 200000, "standby barrel signal consumed power");
            var dispatchCard = node.removeItem(1, 1);
            MachineChecks.advance(mine, 1);
            require(node.feStored() < 200000, "empty card slot still obeyed the barrel");
            for (String card : new String[] {"mine_logic_card", "mine_supply_card"}) {
                node.setItem(1, Chemiera.stack(card, 1));
                long before = node.feStored();
                MachineChecks.advance(mine, 1);
                require(node.feStored() < before, "lower tier still obeyed the barrel: " + card);
            }
            node.setItem(1, dispatchCard);
            long standby = node.feStored();
            MachineChecks.advance(mine, 1);
            require(node.feStored() == standby, "reinsertion lost the selected control mode");
            MineSignal.select(level, pos.above(), barrel);
            MachineChecks.advance(mine, 44);
            require(level.getBlockState(pos.below()).is(Blocks.COAL_ORE), "protected sample mined");
            node.removeItem(5, 1);
            for (int i = 6; i < 12; ++i) node.setItem(i, new ItemStack(Items.STONE, 64));
            MachineChecks.advance(mine, 44);
            require(
                    level.getBlockState(pos.below()).is(Blocks.COAL_ORE),
                    "full output lost real ore");
            for (int i = 6; i < 12; ++i) node.removeItem(i, 64);
            MachineChecks.advance(mine, 2);
            require(
                    level.getBlockState(pos.below()).isAir() && node.getItem(6).is(Items.COAL),
                    "real ore did not reach miner storage");
            press(operator, node, 44, 41);
            node.clearContent();
            barrel.clearContent();
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        } finally {
            operator.discard();
        }

        require(
                level.players().stream().noneMatch(p -> p.getUUID().equals(operator.getUUID())),
                "local operator stayed online");
        level.setBlock(pos.east(), Chemiera.block("deep_drill").defaultBlockState(), 3);
        node.setItem(0, Chemiera.stack("drilling_mud", 1));
        var field = new DeepDeposit(level.getSeed(), DeepDeposit.sector(pos.getX(), pos.getZ()));
        var expected = field.output();
        long power = node.feStored();
        MachineChecks.advance(mine, DeepDeposit.CYCLE);
        require(
                node.getItem(0).isEmpty()
                        && node.feStored() == power - DeepDeposit.CYCLE * DeepDeposit.POWER,
                "unattended deep cycle power or mud mismatch");
        if (expected.pulp()) {
            require(
                    mine.fluid(Direction.DOWN, expected.id(), -expected.quantity(), true)
                            == expected.quantity(),
                    "missing deep pulp");
        } else {
            require(
                    node.itemId(6).equals(expected.id())
                            && node.getItem(6).getCount() == expected.quantity(),
                    "missing deep ore " + expected);
        }
        node.clearContent();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        construction(test);
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS mining protected ore, barrel dispatch and card downgrades, real drops, unattended deep mine, trial, paid blueprint");
    }

    private static void construction(GameTestHelper test) {
        var level = test.getLevel();
        var player = Ports.operator(level);
        var origin = test.absolutePos(new BlockPos(1, 3, 2));
        var trial = MachineChecks.place(level, origin, "trial_station");
        var station = trial.node();
        station.receive(150000);
        require(station.selectProcess("trial_balance_1"), "trial selection");
        station.setItem(0, Chemiera.stack("trial_log", 1));
        station.setItem(1, Chemiera.stack("drilling_mud", 32));
        station.setItem(2, Chemiera.stack("conductive_paste", 16));
        require(trial.fluid(Direction.UP, "chera:biodiesel", 360, true) == 360, "trial fuel input");
        MachineChecks.advance(trial, 401);
        var sheet = station.removeItem(6, 1);
        require(
                sheet.is(Chemiera.item("plant_blueprint"))
                        && station.getItem(7).getCount() == 32
                        && station.getItem(8).getCount() == 16
                        && trial.fluid(Direction.DOWN, "chera:biodiesel", -360, true) == 360,
                "trial did not return all physical samples");
        var sample = MachineChecks.place(level, origin.east(2), "slow_mill").node();
        require(sample.selectProcess("spodumene_milling"), "mill selection");
        sample.receive(12000);
        sample.setItem(0, Chemiera.stack("spodumene", 3));
        level.setBlock(origin.east(), Chemiera.block("signal_wire").defaultBlockState(), 3);
        player.setItemInHand(HAND, sheet);
        use(player, station);
        use(player, sample);
        require(!Gear.text(sheet, "plant_layout").isEmpty(), "blank drawing");
        var target = test.absolutePos(new BlockPos(1, 3, 9));
        var anchor = MachineChecks.place(level, target, "trial_station").node();
        anchor.receive(1200);
        use(player, anchor);
        require(
                level.getBlockState(target.east()).isAir() && anchor.feStored() == 1200,
                "built without materials");
        player.getInventory().setItem(15, Chemiera.stack("signal_wire", 1));
        player.getInventory().setItem(16, Chemiera.stack("slow_mill", 1));
        use(player, anchor);
        require(
                level.getBlockState(target.east()).is(Chemiera.block("signal_wire"))
                        && level.getBlockEntity(target.east(2)) instanceof ProcessNode copy
                        && copy.selectedProcessId().equals("spodumene_milling")
                        && copy.isEmpty()
                        && copy.feStored() == 0
                        && player.getInventory().getItem(15).isEmpty()
                        && player.getInventory().getItem(16).isEmpty()
                        && anchor.feStored() == 400
                        && sample.getItem(0).getCount() == 3,
                "paid construction copied contents, missed selection or failed to pay");
        use(player, anchor);
        require(anchor.feStored() == 400, "completed layout charged twice");
        for (BlockPos start : new BlockPos[] {origin, target}) {
            for (int i = 0; i < 3; i++) {
                if (level.getBlockEntity(start.east(i)) instanceof ProcessNode machine)
                    machine.clearContent();
                level.setBlock(start.east(i), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
}
