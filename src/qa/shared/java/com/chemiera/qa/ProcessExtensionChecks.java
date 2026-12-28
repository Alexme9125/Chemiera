package com.chemiera.qa;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/** Isolated addon using only public production APIs for registration, selection and queries. */
final class ProcessExtensionChecks {
    private ProcessExtensionChecks() {}

    private static Process mill(String id, int count, String note) {
        return new Process(
                id,
                "slow_mill",
                List.of(new Part("minecraft:cobblestone", 1, 10000)),
                List.of(),
                List.of(new Part("minecraft:gravel", count, 10000)),
                List.of(),
                "",
                5,
                10,
                0,
                0,
                "mineral",
                "",
                note,
                false);
    }

    static void register() {
        ChemieraApi.configure(
                "chera_qa",
                r -> {
                    r.add(mill("gravel", 1, "startup"));
                    r.add(mill("retired", 1, "startup"));
                    r.add(
                            new Process(
                                    "tray_test",
                                    "catalytic_pool",
                                    List.of(new Part("minecraft:wooden_pickaxe", 5, 10000)),
                                    List.of(),
                                    List.of(new Part("minecraft:stick", 1, 10000)),
                                    List.of(),
                                    "",
                                    4,
                                    10,
                                    0,
                                    0,
                                    "mineral",
                                    "",
                                    "",
                                    false));
                });
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("extension verification: " + what);
    }

    static void run(GameTestHelper t) {
        var level = t.getLevel();
        require(
                com.chemiera.chera.ProcessData.needsTray(Catalog.process("chera_qa:tray_test")),
                "nonstackable tray capacity");
        var fromPack = Catalog.process("chera_qa:gravel");
        require(
                fromPack != null
                        && fromPack.itemsOut().get(0).amount() == 2
                        && fromPack.note().equals("外部工艺"),
                "pack did not win");
        require(
                Catalog.process("chera_qa:retired") == null
                        && Catalog.process("chera_qa:optional") == null,
                "tombstone or missing dependency");
        require(
                Catalog.process("chera_qa:separation/rock").itemsOut().get(0).bonusChance() == 1250,
                "nested resource");
        var pos = t.absolutePos(new BlockPos(3, 2, 4));
        var table = MachineChecks.place(level, pos, "slow_mill");
        var node = table.node();
        node.setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        require(
                node.receive(200) == 200 && node.selectProcess("chera_qa:gravel"),
                "select pack recipe");
        MachineChecks.advance(table, 5);
        require(
                node.itemId(6).equals("minecraft:gravel")
                        && node.getItem(6).getCount() == 2
                        && node.feStored() == 150,
                "pack batch cost or output");
        node.setItem(6, ItemStack.EMPTY);
        try {
            ChemieraApi.configure("external", r -> r.add(mill("live", 3, "first")));
            require(node.selectProcess("external:live"), "runtime registration not visible");
            MachineChecks.advance(table, 2);
            require(table.number("Progress") == 2, "first two ticks");
            var saved = table.save();
            ChemieraApi.configure("external", r -> r.add(mill("live", 3, "annotation")));
            MachineChecks.advance(table, 1);
            require(table.number("Progress") == 3, "documentation-only edit reset progress");
            ChemieraApi.configure("external", r -> r.add(mill("live", 5, "new cost")));
            MachineChecks.advance(table, 7);
            require(
                    node.getItem(6).isEmpty()
                            && node.getItem(0).getCount() == 1
                            && node.feStored() == 120,
                    "new output committed at old cost");
            var restored = table.restore(saved);
            level.removeBlockEntity(pos);
            level.setBlockEntity(restored);
            var resumed = new TablePorts(level, restored);
            MachineChecks.advance(resumed, 10);
            require(
                    restored.getItem(6).isEmpty()
                            && restored.feStored() == 130
                            && restored.selectedProcessId().equals("external:live"),
                    "changed recipe resumed from disk");
            require(restored.selectProcess("external:live"), "manual restart");
            var stamp = Catalog.processes();
            try {
                ChemieraApi.configure(
                        "external",
                        r ->
                                r.add(
                                        new Process(
                                                "broken",
                                                "slow_mill",
                                                List.of(
                                                        new Part(
                                                                "absent_chemiera_fixture:ore",
                                                                1,
                                                                10000)),
                                                List.of(),
                                                List.of(new Part("minecraft:gravel", 1, 10000)),
                                                List.of(),
                                                "",
                                                4,
                                                10,
                                                0,
                                                0,
                                                "mineral",
                                                "",
                                                "",
                                                false)));
                throw new IllegalStateException("missing material accepted");
            } catch (IllegalArgumentException expected) {
                require(stamp == Catalog.processes(), "rejected update corrupted active snapshot");
            }
            try {
                ChemieraApi.configure(
                        "external",
                        r ->
                                r.add(
                                        new Process(
                                                "impossible",
                                                "slow_mill",
                                                List.of(
                                                        new Part(
                                                                "minecraft:wooden_pickaxe",
                                                                2,
                                                                10000)),
                                                List.of(),
                                                List.of(
                                                        new Part(
                                                                "minecraft:ender_pearl",
                                                                16,
                                                                10000,
                                                                1,
                                                                1250)),
                                                List.of(),
                                                "",
                                                4,
                                                10,
                                                0,
                                                0,
                                                "mineral",
                                                "",
                                                "",
                                                false)));
                throw new IllegalStateException("impossible stack accepted");
            } catch (IllegalArgumentException expected) {
                require(stamp == Catalog.processes(), "impossible stack corrupted active snapshot");
            }
            // The restored controller polls only once every five world ticks while idle.
            t.runAfterDelay(
                    12,
                    () -> {
                        try {
                            require(
                                    restored.getItem(6).getCount() == 5
                                            && restored.feStored() == 80
                                            && restored.getItem(0).isEmpty(),
                                    "manual restart result");
                            ChemieraApi.configure("external", r -> {});
                            require(
                                    Catalog.process("external:live") == null
                                            && !restored.selectProcess("external:live"),
                                    "removal");
                            require(
                                    !restored.canPlaceItem(0, new ItemStack(Items.COBBLESTONE)),
                                    "retired selection fell through");
                            require(restored.selectProcess(""), "release");
                            LoggerFactory.getLogger("ChemieraQA")
                                    .info(
                                            "CHERA-QA PASS extensions Java provider, JSON replace/disable, missing dependency, bonus, live edit, rollback and signed save");
                            PackReloadChecks.run(t);
                        } finally {
                            ChemieraApi.configure("external", r -> {});
                        }
                    });
        } catch (RuntimeException failure) {
            ChemieraApi.configure("external", r -> {});
            throw failure;
        }
    }
}
