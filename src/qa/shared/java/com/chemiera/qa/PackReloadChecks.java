package com.chemiera.qa;

import com.chemiera.chera.data.Catalog;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Installs the actual example archive in the disposable GameTest world, then deselects it. */
final class PackReloadChecks {
    private PackReloadChecks() {}

    static void run(GameTestHelper test) {
        String source = System.getProperty("chera.qa.processPack", "");
        if (source.isBlank() || !Boolean.getBoolean("chera.qa.run")) {
            test.succeed();
            return;
        }
        var baseline = com.chemiera.chera.api.Gameplay.current().definitions();
        var server = test.getLevel().getServer();
        var repository = server.getPackRepository();
        var before = new ArrayList<>(repository.getSelectedIds());
        var target = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("stoneworks.zip");
        try {
            Files.createDirectories(target.getParent());
            Files.copy(Path.of(source), target);
            Files.copy(
                    Path.of(System.getProperty("chera.qa.gameplayPack")),
                    target.resolveSibling("fieldwork.zip"));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        repository.reload();
        var selected = new ArrayList<>(before);
        var id =
                repository.getAvailableIds().stream()
                        .filter(s -> s.endsWith("stoneworks.zip"))
                        .findFirst()
                        .orElseThrow();
        selected.add(id);
        selected.add(
                repository.getAvailableIds().stream()
                        .filter(s -> s.endsWith("fieldwork.zip"))
                        .findFirst()
                        .orElseThrow());
        server.reloadResources(selected).join();
        MaterialTagChecks.run(test);
        CatalystRuleChecks.run(test);
        MachineRuleChecks.run(test);
        FieldRuleChecks.run(test);
        var extra = Catalog.process("stoneworks:milling/stone");
        if (extra == null
                || extra.itemsOut().get(0).bonusChance() != 1250
                || Catalog.process("charcoal_milling").ticks() != 60)
            throw new IllegalStateException("Stoneworks process pack did not win");
        server.reloadResources(before).join();
        MaterialTagChecks.removed();
        if (!baseline.equals(com.chemiera.chera.api.Gameplay.current().definitions())
                || Catalog.processes().stream().anyMatch(p -> p.id().startsWith("fieldwork:")))
            throw new IllegalStateException("Gameplay rule or tagged process leaked after removal");
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS gameplay_pack rules and tag variants, catalyst wear, spent extraction, regeneration and withdrawal");
        if (Catalog.process("stoneworks:milling/stone") != null
                || Catalog.process("charcoal_milling").ticks() != 80)
            throw new IllegalStateException("Pack removal left stale rows");
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS process_pack live server reload, example ZIP, restore built-in, drop deleted ID");
        test.succeed();
    }
}
