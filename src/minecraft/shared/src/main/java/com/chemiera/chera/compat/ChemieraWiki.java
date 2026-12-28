package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.ProcessData;
import com.chemiera.chera.ProcessText;
import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.RecoveryRule;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.MachineLayout;
import com.chemiera.chera.machine.MachineRules;
import com.chemiera.chera.machine.ProcessMenu;
import com.wikiera.core.api.EraWikiProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiSection;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Wikiera articles for the same client snapshot that supplies Chemiera's machine screens. */
public final class ChemieraWiki implements EraWikiProvider {
    private List<Process> source;
    private Gameplay.State rules;
    private Language language;
    private boolean ecology;
    private long revision;

    /** The wiki polls on each frame. A completed sync swaps immutable collections by identity. */
    @Override
    public synchronized long contentRevision() {
        // Initial resource loading precedes item component binding on 26.2. A world
        // transition changes this sentinel even when the built-in catalog is unchanged.
        var rows = Minecraft.getInstance().level == null ? null : Catalog.processes();
        var state = Gameplay.current();
        var locale = Language.getInstance();
        boolean eco = Chemiera.eco();
        if (source != rows || rules != state || language != locale || ecology != eco) {
            source = rows;
            rules = state;
            language = locale;
            ecology = eco;
            revision++;
        }
        return revision;
    }

    @Override
    public void register(WikiBuilder builder) {
        if (Minecraft.getInstance().level == null) return;
        // Use the active resource-pack language for item, fluid, machine and process names alike.
        // Wikiera rebuilds this contribution on language change and falls back to en_us.
        boolean zh = tr("language").equals("zh_cn");
        var active = Catalog.processes().stream().filter(p -> !p.eco() || Chemiera.eco()).toList();
        var byMachine = new LinkedHashMap<String, List<Process>>();
        for (var e : Catalog.entries()) {
            if (e.kind().equals("machine") && !MachineLayout.FIELD_EQUIPMENT.contains(e.id()))
                byMachine.put(e.id(), new ArrayList<>());
        }
        var byGroup = new LinkedHashMap<String, List<Process>>();
        for (String group : ChemieraApi.GROUPS) byGroup.put(group, new ArrayList<>());
        var titles = new LinkedHashMap<String, String>();
        for (Process p : active) {
            byGroup.get(p.group()).add(p);
            byMachine.computeIfAbsent(p.machine(), key -> new ArrayList<>()).add(p);
            titles.put(p.id(), title(p));
        }
        var edition = new Edition(builder, zh, titles);
        int order = 0;
        for (var group : byGroup.entrySet()) {
            String id = group.getKey();
            var batches = group.getValue();
            edition.index(
                    "processes_" + id,
                    "batches_" + id,
                    1,
                    tr("group." + id),
                    batches.isEmpty()
                            ? "chera:catalytic_pool"
                            : MachineRules.icon(batches.get(0).machine()),
                    batches);
            for (int i = 0; i < batches.size(); i++) edition.batch(batches, i);
        }
        for (var machine : byMachine.entrySet()) {
            String id = machine.getKey();
            edition.index(
                    "by_machine_" + path(id),
                    "machine_index",
                    ++order,
                    MachineRules.title(id).getString(),
                    MachineRules.icon(id),
                    machine.getValue());
        }
        edition.recovery();
    }

    private static String tr(String key) {
        return Component.translatable("wiki.chera." + key).getString();
    }

    private static String path(String key) {
        return key.replace(':', '/');
    }

    private static String page(Process p) {
        return "process_" + path(p.id());
    }

    /** Pack text is plain text. Only locally constructed navigation may contain wiki directives. */
    private static String plain(String text) {
        return text.replace("§", "");
    }

    private static String link(String id, String caption) {
        return "§<link;chera:" + id + "#overview;" + plain(caption).replace('>', '›') + ">";
    }

    private static String item(String id) {
        var stack = Chemiera.stack(id, 1);
        return stack.isEmpty() ? id : plain(stack.getHoverName().getString());
    }

    private static String fluid(String id) {
        String name = ProcessMenu.fluidName(id).getString();
        if (name.equals("fluid." + id.replace(':', '.'))) return id;
        return plain(name);
    }

    private static String title(Process p) {
        String key = "wiki.chera.process." + p.id().replace(':', '.').replace('/', '.');
        var original = Catalog.builtin(p.id());
        // A renamed or repurposed batch must not inherit a misleading title from the original.
        if (Language.getInstance().has(key)
                && (original == null || original.note().equals(p.note())))
            return plain(Component.translatable(key).getString());
        String input =
                p.itemsIn().isEmpty()
                        ? fluid(p.fluidsIn().get(0).id())
                        : item(p.itemsIn().get(0).id());
        String output =
                p.itemsOut().isEmpty()
                        ? fluid(p.fluidsOut().get(0).id())
                        : item(p.itemsOut().get(0).id());
        return input + " → " + output;
    }

    private static String materials(List<Part> parts, boolean liquid, boolean zh) {
        return parts.stream()
                .map(
                        p -> {
                            String quantity =
                                    liquid
                                            ? fluid(p.id()) + " " + p.amount() + " mB"
                                            : item(p.id()) + " × " + p.amount();
                            if (p.bonus() > 0) {
                                String percent =
                                        BigDecimal.valueOf(p.bonusChance(), 2)
                                                        .stripTrailingZeros()
                                                        .toPlainString()
                                                + "%";
                                return quantity
                                        + (zh
                                                ? "（另有 " + percent + " 概率多产 " + p.bonus() + "）"
                                                : " (+"
                                                        + p.bonus()
                                                        + " at "
                                                        + percent
                                                        + " chance)");
                            }
                            if (p.chance() < 10000) {
                                String percent =
                                        BigDecimal.valueOf(p.chance(), 2)
                                                        .stripTrailingZeros()
                                                        .toPlainString()
                                                + "%";
                                return quantity
                                        + (zh
                                                ? "（" + percent + " 概率产出）"
                                                : " (" + percent + " chance)");
                            }
                            return quantity;
                        })
                .collect(Collectors.joining("\n"));
    }

    private static String seconds(int ticks) {
        return BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
    }

    private record Edition(WikiBuilder book, boolean zh, Map<String, String> titles) {
        String locale() {
            return zh ? "zh_cn" : "en_us";
        }

        String text(String chinese, String english) {
            return zh ? chinese : english;
        }

        void index(
                String id,
                String category,
                int order,
                String title,
                String icon,
                List<Process> rows) {
            var links = new ArrayList<String>();
            for (Process p : rows) {
                String label = titles.get(p.id());
                // Link labels are drawn as a single unit, unlike surrounding paragraph text.
                links.add(
                        label.length() <= (zh ? 13 : 24)
                                ? link(page(p), label)
                                : link(page(p), text("查看", "Open")) + " " + label);
            }
            var navigation = new ArrayList<WikiBlock>();
            if (!links.isEmpty()) navigation.add(new WikiBlock.Bullets(links));
            navigation.add(
                    new WikiBlock.Paragraph(link("process_index", text("工艺总目", "Process index"))));
            book.addEntry(
                    new WikiEntry(
                            "chera",
                            id,
                            locale(),
                            category,
                            order,
                            title + text("工艺", " processes"),
                            text(
                                    "当前世界可用 " + rows.size() + " 道工艺。",
                                    "Available processes in this world: " + rows.size() + "."),
                            icon,
                            List.of(title),
                            List.of(),
                            List.of(
                                    new WikiSection(
                                            "overview",
                                            text("工艺目录", "Process list"),
                                            navigation))));
        }

        String settings(Process p) {
            if (p.heat() == 0 && p.pressure() == 0) {
                return text(
                        "常温常压（保持 A 档即可，调档无影响）", "Ambient (leave on Auto; tuning has no effect)");
            }
            String heat =
                    p.heat() == 0
                            ? text("常温（调温无影响）", "ambient heat (fixed)")
                            : text("温度 " + p.heat() + " 档", "heat " + p.heat());
            String pressure =
                    p.pressure() == 0
                            ? text("常压（调压无影响）", "ambient pressure (fixed)")
                            : text("压力 " + p.pressure() + " 档", "pressure " + p.pressure());
            if (zh) return heat + "，" + pressure + "（A 档按此运行）";
            return Character.toUpperCase(heat.charAt(0))
                    + heat.substring(1)
                    + ", "
                    + pressure
                    + " (default on Auto)";
        }

        void batch(List<Process> group, int number) {
            Process p = group.get(number);
            String machine = p.machine();
            String name = plain(MachineRules.title(machine).getString());
            var parts = new ArrayList<List<String>>();
            var layout = MachineLayout.of(machine);
            parts.add(List.of(text("使用设备", "Machine"), name));
            if (!p.itemsIn().isEmpty())
                parts.add(List.of(text("投入物品", "Items in"), materials(p.itemsIn(), false, zh)));
            if (!p.fluidsIn().isEmpty())
                parts.add(List.of(text("输入流体", "Fluids in"), materials(p.fluidsIn(), true, zh)));
            if (!p.itemsOut().isEmpty())
                parts.add(List.of(text("产出物品", "Items out"), materials(p.itemsOut(), false, zh)));
            if (!p.fluidsOut().isEmpty())
                parts.add(List.of(text("输出流体", "Fluids out"), materials(p.fluidsOut(), true, zh)));
            var rule = CatalystRule.find(p.catalyst());
            if (layout.catalyst()) {
                String catalystText =
                        p.catalyst().isEmpty()
                                ? text("无须催化剂", "None required")
                                : item(p.catalyst())
                                        + (rule == null
                                                ? text("（不损耗）", " (permanent)")
                                                : text("（会失活，可再生）", " (wears out, regenerable)"));
                parts.add(List.of(text("催化剂", "Catalyst"), catalystText));
            }
            if (layout.controls()) {
                parts.add(List.of(text("推荐档位", "Settings"), settings(p)));
            }
            if (layout.expandable()) {
                var upgrades = new ArrayList<String>();
                if (p.fluidsIn().size() > 2 || p.fluidsOut().size() > 2)
                    upgrades.add(item("mhera:fluid_tank_expansion_upgrade"));
                if (ProcessData.needsTray(p)) upgrades.add(item("mhera:item_tray_upgrade"));
                if (!upgrades.isEmpty())
                    parts.add(List.of(text("所需升级", "Upgrades"), String.join("\n", upgrades)));
            }
            if (p.eco()) {
                parts.add(List.of(text("可选联动", "Optional route"), text("环保纪元", "Ecolera")));
            }
            String cost =
                    p.fe()
                            + " FE/t × "
                            + p.ticks()
                            + text(
                                    " 刻（" + seconds(p.ticks()) + " 秒）= ",
                                    " ticks (" + seconds(p.ticks()) + " s) = ")
                            + (long) p.fe() * p.ticks()
                            + " FE";
            parts.add(List.of(text("耗电", "Energy"), cost));
            var overview = new ArrayList<WikiBlock>();
            overview.add(
                    new WikiBlock.Table(
                            List.of(text("项目", "Parameter"), text("每批用量与条件", "Per batch")), parts));
            if (rule != null) {
                String life =
                        text(
                                "按推荐档位可用 "
                                        + rule.batches()
                                        + " 批。活性低于一半后速度会逐渐下降（最低 "
                                        + rule.minimumEfficiency()
                                        + "%），失活后变为"
                                        + item(rule.spent())
                                        + "，可用物品管道抽出送去再生。",
                                "Lasts "
                                        + rule.batches()
                                        + " batches at the recommended settings. Below half activity the batch slows down (down to "
                                        + rule.minimumEfficiency()
                                        + "%), and once spent it becomes "
                                        + item(rule.spent())
                                        + ", which pipes can extract for regeneration.");
                var regen = rule.regenerationProcess();
                if (regen != null && titles.containsKey(regen.id()))
                    life += " " + link(page(regen), text("再生工艺", "Regeneration"));
                overview.add(
                        new WikiBlock.Callout(
                                WikiBlock.CalloutStyle.INFO, text("催化剂寿命", "Catalyst life"), life));
            }
            var theory = new ArrayList<WikiBlock>();
            if (!p.equation().isBlank()) theory.add(new WikiBlock.Paragraph(plain(p.equation())));
            if (!p.note().isBlank())
                theory.add(new WikiBlock.Paragraph(plain(ProcessText.note(p).getString())));
            var sections = new ArrayList<WikiSection>();
            sections.add(new WikiSection("overview", text("批次配方", "Batch recipe"), overview));
            if (!theory.isEmpty())
                sections.add(
                        new WikiSection(
                                "theory",
                                p.equation().isBlank()
                                        ? text("工艺说明", "Process notes")
                                        : text("反应原理", "Reaction chemistry"),
                                theory));
            var nav = new ArrayList<String>();
            if (group.size() > 1) {
                nav.add(
                        link(
                                page(group.get(Math.floorMod(number - 1, group.size()))),
                                text("上一条", "Previous")));
                nav.add(link(page(group.get((number + 1) % group.size())), text("下一条", "Next")));
            }
            nav.add(link("processes_" + p.group(), tr("group." + p.group())));
            nav.add(link("by_machine_" + path(machine), text("同一设备", "Same machine")));
            if (!machine.contains(":")) nav.add(link(machine, text("设备说明", "Machine details")));
            sections.add(
                    new WikiSection(
                            "related",
                            text("相关工艺", "Related processes"),
                            List.of(new WikiBlock.Paragraph(String.join("  ", nav)))));
            var tags = new ArrayList<>(List.of(p.id(), machine, name));
            var bindings = new ArrayList<String>();
            for (var lane : List.of(p.itemsIn(), p.fluidsIn(), p.itemsOut(), p.fluidsOut()))
                for (var part : lane) tags.add(part.id());
            // Dedicated item articles sort first. Bind intermediate products to their process
            // without redirecting a Machinera or vanilla product away from its own book.
            for (Part out : p.itemsOut()) if (out.id().startsWith("chera:")) bindings.add(out.id());
            for (Part out : p.fluidsOut())
                if (out.id().startsWith("chera:")) {
                    bindings.add(out.id());
                    bindings.add(out.id() + "_cell");
                    bindings.add(out.id() + "_bucket");
                }
            book.addEntry(
                    new WikiEntry(
                            "chera",
                            page(p),
                            locale(),
                            "batches_" + p.group(),
                            1000 + number,
                            titles.get(p.id()),
                            name + " · " + tr("group." + p.group()),
                            MachineRules.icon(machine),
                            tags,
                            bindings,
                            sections));
        }

        void recovery() {
            var rows = new ArrayList<List<String>>();
            for (var method :
                    Gameplay.current().recovery().values().stream()
                            .sorted(RecoveryRule.ORDER)
                            .toList()) {
                var feed = new ArrayList<String>();
                if (!method.item().isEmpty())
                    feed.add(item(method.materialItem()) + " × " + method.count());
                if (!method.fluid().isEmpty())
                    feed.add(fluid(method.materialFluid()) + " " + method.amount() + " mB");
                rows.add(
                        List.of(
                                String.join("\n", feed),
                                method.percent() + "%",
                                method.fePerTick()
                                        + " FE/t × "
                                        + method.ticks()
                                        + text(" 刻", " ticks")));
            }
            var blocks = new ArrayList<WikiBlock>();
            if (!rows.isEmpty())
                blocks.add(
                        new WikiBlock.Table(
                                List.of(
                                        text("原料", "Inputs"),
                                        text("恢复比例", "Restored"),
                                        text("功率与时间", "Power and time")),
                                rows));
            blocks.add(
                    new WikiBlock.Paragraph(
                            link("pumpjack", text("抽油机", "Pumpjack"))
                                    + "  "
                                    + link("route_oil", text("油田开采", "Oil production"))));
            book.addEntry(
                    new WikiEntry(
                            "chera",
                            "oil_recovery",
                            locale(),
                            "routes",
                            4,
                            text("油田增产", "Oil recovery"),
                            text(
                                    "每种措施每片油田限用一次。恢复比例按初始储量计算。",
                                    "Each method works once per field. Percentages refer to the initial reserve."),
                            "chera:pumpjack",
                            List.of("recovery"),
                            List.of(),
                            List.of(
                                    new WikiSection(
                                            "overview",
                                            text("驱油措施", "Recovery methods"),
                                            blocks))));
        }
    }
}
