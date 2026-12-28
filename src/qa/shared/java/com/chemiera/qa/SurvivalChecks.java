package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.machine.ProcessNode;
import com.machinera.mhera.machine.FuelGenerator;
import com.machinera.mhera.power.WorldPowerPort;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/**
 * Runs alongside first_fertilizer. The two devices here share a face and start completely empty.
 */
final class SurvivalChecks {
    private static final int POWER = 24;
    private static final int DURATION = 160;

    private SurvivalChecks() {}

    static void start(GameTestHelper t) {
        var level = t.getLevel();
        var sourcePos = t.absolutePos(new BlockPos(9, 1, 10));
        var kilnPos = t.absolutePos(new BlockPos(10, 1, 10));
        level.setBlock(sourcePos, Chemiera.block("mhera:generator").defaultBlockState(), 3);
        level.setBlock(kilnPos, Chemiera.block("chera:pyrolyzer").defaultBlockState(), 3);
        var source = level.getBlockEntity(sourcePos);
        var sink = level.getBlockEntity(kilnPos);
        if (!(source instanceof WorldPowerPort generator)
                || !(source instanceof MenuProvider provider)
                || !(sink instanceof ProcessNode kiln)) {
            t.fail("Missing survival generator or pyrolyzer");
            return;
        }
        if (generator.feStored() != 0 || kiln.feStored() != 0) t.fail("Unexpected initial FE");

        // Insert ordinary stacks through their menus. The only energy source is one coal.
        var player = Ports.operator(level);
        player.setPos(sourcePos.getX() + .5, sourcePos.getY(), sourcePos.getZ() - 2);
        var generatorMenu = provider.createMenu(1, player.getInventory(), player);
        var kilnMenu = kiln.createMenu(2, player.getInventory(), player);
        var fuel = generatorMenu.getSlot(0);
        var grain = kilnMenu.getSlot(0);
        if (!grain.safeInsert(new ItemStack(Items.WHEAT, 4)).isEmpty()
                || !fuel.safeInsert(new ItemStack(Items.COAL)).isEmpty()) {
            t.fail("Survival material rejected by fuel or process slot");
        }
        var ports = new TablePorts(level, kiln);
        t.runAtTickTime(
                120,
                () -> {
                    long work = ports.number("Progress");
                    if (fuel.hasItem()
                            || work <= 0
                            || work >= DURATION
                            || kiln.feStored() <= 0
                            || grain.getItem().getCount() != 4
                            || kilnMenu.getSlot(6).hasItem()) {
                        t.fail(
                                "Coal did not power the adjacent pyrolyzer, progress "
                                        + work
                                        + " and stored FE "
                                        + kiln.feStored());
                    }
                    long generated = generator.feStored() + kiln.feStored() + work * POWER;
                    if (generated <= 0 || generated % FuelGenerator.DEFAULT_ENERGY_PER_TICK != 0)
                        t.fail("Unbalanced generator output at tick 120, total FE " + generated);
                    LoggerFactory.getLogger("chera_qa")
                            .info(
                                    "CHERA-QA PASS survival_power one coal, {} FE stored in pyrolyzer, {} FE spent after {} process ticks",
                                    kiln.feStored(),
                                    work * POWER,
                                    work);
                });
        t.runAtTickTime(
                178,
                () -> {
                    if (grain.hasItem()
                            || !kiln.itemId(6).equals("chera:plant_ash")
                            || kiln.getItem(6).getCount() != 2
                            || !kiln.getItem(7).is(Items.CHARCOAL)
                            || kiln.getItem(7).getCount() != 1)
                        t.fail("Coal-powered pyrolysis did not produce two ash and one charcoal");
                    long produced = generator.feStored() + kiln.feStored() + DURATION * POWER;
                    if (produced % FuelGenerator.DEFAULT_ENERGY_PER_TICK != 0)
                        t.fail(
                                "Unbalanced generator output after processing, total FE "
                                        + produced);
                    LoggerFactory.getLogger("chera_qa")
                            .info(
                                    "CHERA-QA PASS survival_batch 4 wheat, 3840 FE, 2 ash and 1 charcoal");
                });
    }
}
