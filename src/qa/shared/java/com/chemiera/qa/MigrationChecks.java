package com.chemiera.qa;

import static com.chemiera.qa.MigrationStore.*;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.previous.OldController;
import com.chemiera.chera.previous.OldLane;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.LoggerFactory;

/**
 * Synchronous migration cases on one pad cell. Never edits a real save or the active recipe list.
 */
final class MigrationChecks {
    private static final String POOL = "mhera:chemical_reaction/";
    private final ServerLevel level;
    private final BlockPos pos;
    private final ServerPlayer player;
    private BlockEntity machine;

    private MigrationChecks(GameTestHelper test) {
        level = test.getLevel();
        pos = test.absolutePos(new BlockPos(11, 3, 2));
        player = Ports.operator(level);
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 2);
    }

    static void run(GameTestHelper test) {
        try {
            ChemicalReactionRecipes.class.getMethod("revision");
        } catch (NoSuchMethodException oldHost) {
            verifyHooks(true);
            var suite = new MigrationChecks(test);
            try {
                suite.legacy();
                LoggerFactory.getLogger("chera_qa")
                        .info(
                                "CHERA-QA PASS legacy_migration held automatic acid pickling, full CO2 outlet, one fermentation restart, charged blast furnace across saves");
            } finally {
                suite.clear();
            }
            return;
        }
        verifyHooks(false);
        var suite = new MigrationChecks(test);
        try {
            suite.pickling(false);
            suite.pickling(true);
            suite.fermentation();
            suite.sharedLanes();
            suite.workshop();
            suite.selection();
            LoggerFactory.getLogger("chera_qa")
                    .info(
                            "CHERA-QA PASS migration held pickling, carbon outlet, signed resume, shared feed, gas retained, stale selection");
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(
                    "Missing or incompatible public selection endpoint", problem);
        } finally {
            suite.clear();
        }
    }

    private static void verifyHooks(boolean legacy) {
        var loader = MigrationChecks.class.getClassLoader();
        try {
            String base = "com.machinera.mhera.industrial.";
            for (String node : new String[] {"ChemicalPoolNode", "WorkshopNode"}) {
                check(
                        OldController.class.isAssignableFrom(
                                        Class.forName(base + node, false, loader))
                                == legacy,
                        "unexpected batch guard on " + node);
            }
            check(
                    OldLane.class.isAssignableFrom(
                                    Class.forName(base + "ChemicalPoolNode$Channel", false, loader))
                            == legacy,
                    "unexpected lane access");
            for (String block : new String[] {"ChemicalPoolBlock", "WorkshopBlock"}) {
                check(
                        injected(Class.forName(base + block, false, loader), "chera$notify")
                                == legacy,
                        "unexpected controller interaction on " + block);
            }
            boolean orePlatform = loader.getResource("chera.legacy_ore_tags.json") != null;
            if (orePlatform)
                check(
                        injected(
                                        Class.forName(base + "ChemicalPoolNative", false, loader),
                                        "chera$deferredIngots")
                                == legacy,
                        "unexpected tag guard");
            LoggerFactory.getLogger("chera_qa")
                    .info(
                            "CHERA-QA PASS mixin_selection batch={} ore={}",
                            legacy,
                            orePlatform ? String.valueOf(legacy) : "absent");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Missing controller in fixture", e);
        }
    }

    private static boolean injected(Class<?> type, String name) {
        return java.util.Arrays.stream(type.getDeclaredMethods())
                .anyMatch(method -> method.getName().contains(name));
    }

    private void clear() {
        if (machine != null) {
            var menu = menu();
            for (int i = 0; i < menu.slots.size() - 36; i++) menu.getSlot(i).set(ItemStack.EMPTY);
            machine = null;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    private void place(String name) {
        clear();
        level.setBlock(pos, Chemiera.block("mhera:" + name).defaultBlockState(), 3);
        machine = level.getBlockEntity(pos);
        check(machine instanceof MenuProvider, "missing controller " + name);
    }

    private AbstractContainerMenu menu() {
        return ((MenuProvider) machine).createMenu(7, player.getInventory(), player);
    }

    private CompoundTag snapshot() {
        return save(level, machine);
    }

    private void reload(CompoundTag tag) {
        machine = restore(level, machine, tag);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void tick(int count) {
        var host = (EntityBlock) machine.getBlockState().getBlock();
        var ticker =
                host.getTicker(level, machine.getBlockState(), (BlockEntityType) machine.getType());
        check(ticker != null, "missing server ticker");
        for (int n = 0; n < count; n++) ticker.tick(level, pos, machine.getBlockState(), machine);
    }

    private static void previous(
            CompoundTag data, String id, boolean automatic, int progress, int duration) {
        data.putLong("fe", 16000);
        data.putString("mhera_ch_sel_0", automatic ? "" : POOL + id);
        data.putString("mhera_ch_act_0", POOL + id);
        data.putInt("mhera_ch_prog_0", progress);
        data.putInt("mhera_ch_dur_0", duration);
        data.remove("mhera_ch_stamp_0");
        data.remove("mhera_ch_wait_0");
        data.remove("mhera_ch_pinned_0");
    }

    private void pickling(boolean automatic) {
        place("chemical_reaction_pool");
        menu().getSlot(0).set(Chemiera.stack("mhera:steel_ingot", 4));
        var old = snapshot();
        previous(old, "steel_pickling", automatic, 45, 60);
        liquid(old, "in0", "mhera:hydrochloric_acid", 100);
        reload(old);
        for (int n = 0; n < 2; n++) {
            tick(24);
            var data = snapshot();
            check(
                    number(data, "mhera_ch_wait_0") == 10,
                    "removed pickling operation was not suspended");
            check(
                    number(data, "mhera_ch_prog_0") == 45 && number(data, "fe") == 16000,
                    "held batch spent FE or lost progress");
            check(text(data, "mhera_ch_act_0").equals(POOL + "steel_pickling"), "lost old target");
            check(
                    text(data, "mhera_ch_sel_0").equals(automatic ? "" : POOL + "steel_pickling"),
                    "lock changed");
            check(
                    volume(data, "in0") == 100
                            && menu().getSlot(0).getItem().getCount() == 4
                            && !menu().getSlot(6).hasItem(),
                    "pickling created plates or deducted acid");
            reload(data);
        }
    }

    private void legacy() {
        place("chemical_reaction_pool");
        menu().getSlot(0).set(Chemiera.stack("mhera:steel_ingot", 4));
        var old = snapshot();
        previous(old, "steel_pickling", true, 45, 60);
        liquid(old, "in0", LegacyMaterials.canonical("mhera:hydrochloric_acid"), 100);
        reload(old);
        for (int n = 0; n < 2; n++) {
            tick(20);
            var data = snapshot();
            check(
                    machine instanceof OldController hold
                            && hold.chera$heldRecipe().equals(POOL + "steel_pickling"),
                    "legacy pool guard absent");
            check(
                    number(data, "mhera_ch_prog_0") == 45
                            && number(data, "fe") == 16000
                            && volume(data, "in0") == 100,
                    "legacy automatic batch spent FE or feed");
            check(
                    menu().getSlot(0).getItem().getCount() == 4 && !menu().getSlot(6).hasItem(),
                    "legacy steel duplicated");
            if (n == 0) reload(data);
        }
        ((OldController) machine).chera$releaseBatch();
        check(number(snapshot(), "mhera_ch_prog_0") == 0, "legacy pool failed to acknowledge hold");

        place("heated_chemical_reaction_pool");
        menu().getSlot(0).set(new ItemStack(Items.SUGAR, 8));
        old = snapshot();
        previous(old, "sugar_fermentation", true, 90, 120);
        liquid(old, "in0", "minecraft:water", 1000);
        liquid(old, "out1", "minecraft:water", 8000);
        reload(old);
        tick(6);
        var wait = snapshot();
        check(
                number(wait, "fe") == 16000
                        && number(wait, "mhera_ch_prog_0") == 90
                        && text(wait, "mhera_ch_act_0").equals(POOL + "sugar_fermentation"),
                "legacy automatic job switched on a full CO2 tank");
        liquid(wait, "out1", "", 0);
        reload(wait);
        tick(60);
        var halfway = snapshot();
        check(
                number(halfway, "mhera_ch_prog_0") == 60,
                "legacy recipe change did not restart once");
        reload(halfway);
        tick(60);
        var complete = snapshot();
        check(
                volume(complete, "out0") == 160
                        && volume(complete, "out1") == 120
                        && volume(complete, "in0") == 0
                        && !menu().getSlot(0).hasItem()
                        && number(complete, "fe") == 4480,
                "legacy recipe did not resume exactly once");

        place("blast_furnace");
        menu().getSlot(0).set(new ItemStack(Items.IRON_INGOT));
        old = snapshot();
        old.putString("mhera_recipe", "blast_furnace/iron_ingot_air_to_steel_ingot");
        old.putInt("mhera_progress", 1000);
        old.putInt("mhera_work_duration", 4000);
        old.putInt("mhera_heat", 3500);
        liquid(old, "feed", "mhera:air", 3000);
        reload(old);
        for (int n = 0; n < 2; n++) {
            tick(5);
            var held = snapshot();
            check(
                    machine instanceof OldController guard && !guard.chera$heldRecipe().isEmpty(),
                    "legacy furnace guard absent");
            check(
                    number(held, "mhera_progress") == 1000
                            && volume(held, "feed") == 3000
                            && menu().getSlot(0).getItem().is(Items.IRON_INGOT),
                    "legacy furnace changed metered gas");
            if (n == 0) reload(held);
        }
        ((OldController) machine).chera$releaseBatch();
        check(
                number(snapshot(), "mhera_progress") == 0 && volume(snapshot(), "feed") == 3000,
                "legacy release changed stored gas");
    }

    private void fermentation() {
        place("heated_chemical_reaction_pool");
        menu().getSlot(0).set(new ItemStack(Items.SUGAR, 8));
        var old = snapshot();
        previous(old, "sugar_fermentation", false, 90, 120);
        liquid(old, "in0", "minecraft:water", 1000);
        liquid(old, "out1", "minecraft:water", 8000);
        reload(old);
        tick(8);
        var blocked = snapshot();
        check(
                number(blocked, "mhera_ch_wait_0") == 3 && number(blocked, "mhera_ch_prog_0") == 0,
                "missing CO2 tank should restart and wait");
        check(
                number(blocked, "fe") == 16000 && volume(blocked, "in0") == 1000,
                "blocked outlet spent reagents");
        liquid(blocked, "out1", "", 0);
        reload(blocked);
        tick(60);
        var halfway = snapshot();
        check(
                number(halfway, "mhera_ch_prog_0") == 60
                        && number(halfway, "mhera_ch_stamp_0") != 0,
                "missing in-flight marker");
        reload(halfway);
        tick(59);
        check(
                menu().getSlot(0).getItem().getCount() == 8 && volume(snapshot(), "out0") == 0,
                "early settlement");
        tick(1);
        var done = snapshot();
        check(
                volume(done, "out0") == 160
                        && volume(done, "out1") == 120
                        && number(done, "fe") == 4480,
                "fermentation did not finish once after reloading");
        check(
                !menu().getSlot(0).hasItem() && volume(done, "in0") == 0,
                "fermentation feed not settled");
    }

    private void sharedLanes() {
        place("chemical_reaction_pool");
        menu().getSlot(13).set(Chemiera.stack("mhera:rapid_reaction_upgrade", 1));
        var start = snapshot();
        previous(start, "cobblestone", false, 0, 40);
        start.putString("mhera_ch_sel_1", POOL + "cobblestone");
        liquid(start, "in0", "minecraft:water", 100);
        liquid(start, "in1", "minecraft:lava", 2);
        reload(start);
        tick(39);
        var before = snapshot();
        check(
                number(before, "mhera_ch_prog_0") == 39
                        && number(before, "mhera_ch_prog_1") == 0
                        && number(before, "mhera_ch_wait_1") == 7,
                "second lane double-booked the last input");
        tick(1);
        var after = snapshot();
        check(
                number(after, "fe") == 15360
                        && menu().getSlot(6).getItem().getCount() == 1
                        && volume(after, "in0") == 0,
                "shared lane charged twice or duplicated result");
    }

    private void workshop() {
        place("blast_furnace");
        menu().getSlot(0).set(new ItemStack(Items.IRON_INGOT));
        var old = snapshot();
        old.putString("mhera_recipe", "blast_furnace/iron_ingot_air_to_steel_ingot");
        old.putInt("mhera_progress", 1000);
        old.putInt("mhera_work_duration", 4000);
        old.putInt("mhera_heat", 3500);
        old.remove("mhera_work_stamp");
        liquid(old, "feed", "mhera:air", 3000);
        reload(old);
        for (int n = 0; n < 2; n++) {
            tick(4);
            var blocked = snapshot();
            check(
                    number(blocked, "mhera_work_wait") == 12
                            && number(blocked, "mhera_work_gas") == 1000,
                    "unverified blast charge or loss of metered gas");
            check(
                    volume(blocked, "feed") == 3000
                            && number(blocked, "mhera_progress") == 1000
                            && menu().getSlot(0).getItem().is(Items.IRON_INGOT),
                    "blast furnace debited an old charge");
            reload(blocked);
        }
        place("centrifuge");
        menu().getSlot(0).set(Chemiera.stack("mhera:slag", 1));
        old = snapshot();
        old.putString("mhera_recipe", "centrifuge/slag_to_small_gold_dust");
        old.putInt("mhera_progress", 499);
        old.putInt("mhera_work_duration", 500);
        old.putLong("fe", 9000);
        reload(old);
        tick(2);
        var parked = snapshot();
        check(
                number(parked, "mhera_work_wait") == 10
                        && number(parked, "fe") == 9000
                        && menu().getSlot(0).hasItem(),
                "retired centrifuge charged or warmed");
    }

    private void selection() throws ReflectiveOperationException {
        place("chemical_reaction_pool");
        var menu = menu();
        var original = player.containerMenu;
        player.containerMenu = menu;
        // Resolve only the known public extension contract so the same fixture loads on old hosts.
        try {
            var request = Class.forName("com.machinera.mhera.network.ReactionPackets$Choice");
            var constructor =
                    request.getConstructor(long.class, int.class, int.class, String.class);
            var choose = menu.getClass().getMethod("choose", ServerPlayer.class, request);
            long revision = (Long) ChemicalReactionRecipes.class.getMethod("revision").invoke(null);
            String key = POOL + "cobblestone";
            check(!menu.clickMenuButton(player, 128), "legacy recipe ordinal was accepted");
            choose.invoke(menu, player, constructor.newInstance(revision, 8, 0, key));
            check(text(snapshot(), "mhera_ch_sel_0").isEmpty(), "wrong menu id was accepted");
            choose.invoke(menu, player, constructor.newInstance(revision, 7, 0, key));
            check(text(snapshot(), "mhera_ch_sel_0").equals(key), "valid named recipe rejected");
            check(
                    number(snapshot(), "mhera_ch_stamp_0") != 0,
                    "new manual choice treated as unsigned legacy job");
            choose.invoke(
                    menu, player, constructor.newInstance(revision - 1, 7, 0, POOL + "stone"));
            check(text(snapshot(), "mhera_ch_sel_0").equals(key), "expired recipe chosen");
        } finally {
            player.containerMenu = original;
        }
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException("Industrial migration QA: " + reason);
    }
}
