package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.machine.ProcessMenu;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.HeatTier;
import com.wikiera.core.api.EraWikiProvider;
import com.wikiera.core.loader.WikiJsonLoader;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiSection;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Both Machinera pools use the host's filtered reaction list, including pack overrides. */
public final class ReactionWiki implements EraWikiProvider {
    private static final String PULP = "mhera:chemical_reaction/wood_pulp_paper";
    private List<ChemicalReactionRecipe> recipes;
    private Language language;
    private long revision;

    @Override
    public synchronized long contentRevision() {
        // Initial resource loading precedes item component binding on 26.2. A world
        // transition changes this sentinel even when the built-in catalog is unchanged.
        var active = Minecraft.getInstance().level == null ? null : ChemicalReactionRecipes.all();
        var locale = Language.getInstance();
        if (recipes != active || language != locale) {
            recipes = active;
            language = locale;
            revision++;
        }
        return revision;
    }

    @Override
    public void register(WikiBuilder builder) {
        if (Minecraft.getInstance().level == null) return;
        boolean zh = Component.translatable("wiki.chera.language").getString().equals("zh_cn");
        registerHostEntries(builder, zh ? "zh_cn" : "en_us");
        for (boolean heated : new boolean[] {false, true}) {
            var name =
                    heated
                            ? (zh ? "加热反应表" : "Heated reactions")
                            : (zh ? "常温反应表" : "Ambient reactions");
            var machine =
                    heated ? "mhera:heated_chemical_reaction_pool" : "mhera:chemical_reaction_pool";
            var sections = new ArrayList<WikiSection>();
            var links = new ArrayList<String>();
            var materials = new LinkedHashSet<String>();
            for (var tier : HeatTier.values()) {
                if ((tier != HeatTier.NONE) != heated) continue;
                String label =
                        switch (tier) {
                            case LOW -> zh ? "低热" : "Low heat";
                            case MEDIUM -> zh ? "中热" : "Medium heat";
                            case HIGH -> zh ? "高热" : "High heat";
                            default -> zh ? "常温" : "Ambient";
                        };
                // Different wood species have separate recipe IDs. Only identical displayed
                // batches collapse. A changed quantity or byproduct remains a distinct row.
                var rows = new LinkedHashSet<List<String>>();
                for (var r : ChemicalReactionRecipes.all()) {
                    if (r.heatTier() != tier) continue;
                    var inputs = new ArrayList<String>();
                    var outputs = new ArrayList<String>();
                    for (var i : r.itemInputs()) {
                        String id = i.idOrTag();
                        boolean log =
                                (r.id().equals(PULP) || r.id().startsWith(PULP + "_"))
                                        && (id.endsWith("_log")
                                                || id.endsWith("_wood")
                                                || id.equals("#chera:pulp_logs"));
                        String material =
                                log ? (zh ? "同种原木或木块" : "Matching logs or wood") : item(id, zh);
                        inputs.add(material + " × " + i.count());
                    }
                    for (var f : r.fluidInputs()) inputs.add(fluid(f));
                    for (var i : r.itemOutputs())
                        outputs.add(item(i.itemId(), zh) + " × " + i.count());
                    for (var f : r.fluidOutputs()) outputs.add(fluid(f));
                    materials.addAll(inputs);
                    materials.addAll(outputs);
                    rows.add(
                            List.of(
                                    String.join("\n", inputs),
                                    String.join("\n", outputs),
                                    r.effectiveEnergyPerTick()
                                            + " FE/t\n"
                                            + r.duration()
                                            + (zh ? " 刻" : " ticks")));
                }
                if (rows.isEmpty()) continue;
                sections.add(
                        new WikiSection(
                                tier.id(),
                                label,
                                List.of(
                                        new WikiBlock.Table(
                                                zh
                                                        ? List.of("原料", "产物", "功率与耗时")
                                                        : List.of(
                                                                "Inputs",
                                                                "Products",
                                                                "Power and time"),
                                                List.copyOf(rows)))));
                links.add("§<link;chera:" + page(heated) + "#" + tier.id() + ";" + label + ">");
            }
            var intro = new ArrayList<WikiBlock>();
            intro.add(
                    new WikiBlock.Paragraph(
                            "§<link;"
                                    + machine
                                    + "#overview;"
                                    + (zh ? "设备说明" : "Machine")
                                    + ">  §<link;chera:machinera_changes#overview;"
                                    + (zh ? "配方变化" : "Recipe changes")
                                    + ">"));
            if (!links.isEmpty()) intro.add(new WikiBlock.Paragraph(String.join("  ", links)));
            sections.add(0, new WikiSection("overview", zh ? "反应条件" : "Conditions", intro));
            builder.addEntry(
                    new WikiEntry(
                            "chera",
                            page(heated),
                            zh ? "zh_cn" : "en_us",
                            "routes",
                            heated ? 7 : 6,
                            name,
                            heated
                                    ? (zh
                                            ? "按每批用量列出机电纪元加热化学反应池当前生效的配方，表中功率已包含加热耗电。"
                                            : "Active recipes in the Machinera Heated Chemical Reaction Pool per batch. Listed power includes heating.")
                                    : (zh
                                            ? "按每批用量列出机电纪元常温化学反应池当前生效的配方。"
                                            : "Active recipes in the Machinera Chemical Reaction Pool per batch."),
                            machine,
                            List.copyOf(materials),
                            List.of(),
                            sections));
        }
    }

    // Wikiera merges SPI contributions after the base book. Load the localized overrides
    // from Chemiera's namespace, respecting resource pack edits without a pack-order race.
    private static void registerHostEntries(WikiBuilder builder, String lang) {
        var resources = Minecraft.getInstance().getResourceManager();
        var folder = "era_wiki/linked/mhera/" + lang;
        var pages =
                resources.listResources(
                        folder,
                        id -> id.getNamespace().equals("chera") && id.getPath().endsWith(".json"));
        for (var entry : pages.entrySet()) {
            String path = entry.getKey().getPath();
            String id = path.substring(folder.length() + 1, path.length() - 5);
            try (var reader = entry.getValue().openAsReader()) {
                builder.addEntry(
                        WikiJsonLoader.parseEntry(
                                "mhera",
                                lang,
                                id,
                                reader.lines().collect(Collectors.joining("\n"))));
            } catch (IOException failure) {
                throw new UncheckedIOException("Could not read " + path, failure);
            }
        }
    }

    private static String page(boolean heated) {
        return heated ? "heated_reactions" : "ambient_reactions";
    }

    private static String item(String id, boolean zh) {
        if (id.startsWith("#")) {
            String key = id.substring(id.indexOf(':') + 1);
            return switch (key) {
                case "sand", "sands", "sands/normal" -> zh ? "沙子" : "Sand";
                case "cobblestone", "cobblestones" -> zh ? "圆石" : "Cobblestone";
                case "fertilizers" -> zh ? "肥料" : "Fertilizer";
                case "dusts/salt" -> zh ? "矿物盐" : "Mineral salt";
                case "gravel", "gravels" -> zh ? "沙砾" : "Gravel";
                case "dusts/clay" -> zh ? "黏土粉" : "Clay dust";
                case "dusts/sulfur" -> zh ? "硫粉" : "Sulfur dust";
                case "dusts/coal" -> zh ? "煤粉" : "Coal dust";
                case "dusts/redstone" -> zh ? "红石" : "Redstone";
                case "dusts/diamond" -> zh ? "钻石粉" : "Diamond dust";
                case "dusts/obsidian" -> zh ? "黑曜石粉" : "Obsidian dust";
                case "dusts/lapis" -> zh ? "青金石粉" : "Lapis dust";
                default -> id;
            };
        }
        var stack = Chemiera.stack(id, 1);
        return stack.isEmpty() ? id : stack.getHoverName().getString().replace("§", "");
    }

    private static String fluid(ChemicalReactionRecipe.FluidAmount f) {
        String name = ProcessMenu.fluidName(f.fluidId()).getString().replace("§", "");
        if (name.startsWith("fluid.")) name = f.fluidId();
        return name + " " + f.amountMb() + " mB";
    }
}
