package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.ProcessText;
import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.machinera.mhera.gui.AuthoredScreen;
import com.machinera.mhera.gui.PanelCanvas;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Instrument panel shared by all supported loaders. Coordinates are native inventory pixels. */
final class ProcessScreen extends AuthoredScreen<ProcessMenu> {
    // Use the host's own sprite sheet so resource packs also skin this machine.
    private static final String POOL = "guichemicalpool";
    private static final int INK = 0xff323b48,
            TEAL = 0xff1c687c,
            TEXT = 0xffcee4e8,
            LCD = 0xff8de6ee,
            AMBER = 0xffe8b236,
            GREEN = 0xff3ce862;
    private static final int MID = ProcessMenu.CENTER_X;
    private static final Rect INFO = new Rect(ProcessMenu.WIDTH + 4, 4, 10, 10);
    private static final Rect POWER = new Rect(7, 35, 18, 45);
    private static final Rect INPUT_LABEL = new Rect(ProcessMenu.IN_X - 35, 14, 70, 13);
    private static final Rect OUTPUT_LABEL = new Rect(ProcessMenu.OUT_X - 35, 14, 70, 13);
    private static final Rect STATUS_LINE = new Rect(101, 17, 84, 13);
    private static final Rect ENERGY_LINE = new Rect(101, 30, 84, 13);
    private static final Rect PROGRESS = new Rect(111, 75, 64, 15);
    private static final Rect HEAT = new Rect(102, 94, 40, 14);
    private static final Rect PRESSURE = new Rect(144, 94, 40, 14);
    private static final Rect PICK = new Rect(102, 94, 82, 14);
    private static final Rect PREV = new Rect(8, 115, 16, 14);
    private static final Rect AUTO = new Rect(26, 115, 28, 14);
    private static final Rect NEXT = new Rect(56, 115, 16, 14);
    private static final Rect PRODUCT = new Rect(74, 115, 142, 14);
    private static final Rect PAUSE = new Rect(218, 115, 42, 14);
    private static final Rect CANCEL = new Rect(218, 130, 42, 14);
    private static final Rect PAGE_PREV = new Rect(32, 20, 16, 14);
    private static final Rect PAGE_NEXT = new Rect(85, 20, 16, 14);
    private static final Rect PAGE_AUTO = new Rect(177, 20, 39, 14);
    private static final Rect PAGE_CLOSE = new Rect(218, 20, 39, 14);
    private static final int ROW_Y = 37, ROW_H = 13;
    private static final Rect ROWS = new Rect(32, ROW_Y, 225, ProcessMenu.PAGE_SIZE * ROW_H);
    private static final String[] STATUS = {
        "ready",
        "running",
        "power",
        "blocked",
        "tank_upgrade",
        "tray_upgrade",
        "need_catalyst",
        "paused",
        "assembly",
        "missing",
        "spent",
        "unavailable",
        "profile_removed",
        "profile_conflict"
    };
    private int openingX = Integer.MIN_VALUE, openingY;
    private boolean pointerMoved;

    ProcessScreen(ProcessMenu menu, Inventory bag, Component title) {
        super(menu, bag, title, ProcessMenu.WIDTH, ProcessMenu.HEIGHT);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.chera." + key, args);
    }

    private static Component text(String label) {
        return Component.literal(label);
    }

    private Component status() {
        int n = menu.value(8);
        if (n >= ProcessNode.OIL && n < ProcessNode.OIL + Plant.STATUS.length)
            return tr("oil." + Plant.STATUS[n - ProcessNode.OIL]);
        return tr(STATUS[n < STATUS.length ? n : 0]);
    }

    private record Rect(int x, int y, int w, int h) {
        boolean contains(int px, int py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }

        void label(PanelCanvas c, Component caption, int ink) {
            c.fittedText(caption, x + w / 2, y + (h - 7) / 2, w - 5, ink);
        }

        void button(PanelCanvas c, Component caption, int mx, int my) {
            boolean hover = contains(mx, my);
            int light = hover ? 0xffeef4fa : 0xffdce4ec;
            int shade = hover ? 0xff6b7a8c : 0xff5a6675;
            c.fill(x, y, x + w, y + h, 0xff181d24);
            c.fill(x + 1, y + 1, x + w - 1, y + h - 1, light);
            c.fill(x + 2, y + 2, x + w - 1, y + h - 1, shade);
            c.fill(x + 2, y + 2, x + w - 2, y + h - 2, hover ? 0xffbecad6 : 0xffa6b3c0);
            label(c, caption, INK);
        }

        void readout(PanelCanvas c, boolean selected, boolean hover) {
            c.fill(x, y, x + w, y + h, selected ? 0xff2e9eb8 : 0xff181d24);
            c.fill(x + 1, y + 1, x + w - 1, y + h - 1, selected ? 0xff34758c : 0xff283544);
            c.fill(
                    x + 2,
                    y + 2,
                    x + w - 1,
                    y + h - 1,
                    selected ? 0xff1d3d4d : hover ? 0xff22303e : 0xff16202a);
        }
    }

    private Process view() {
        Process selected = menu.recipe(6);
        return selected != null ? selected : menu.recipe(7);
    }

    private static Component item(Part p) {
        return Chemiera.stack(p.id(), 1).getHoverName();
    }

    private static String parts(List<Part> items, List<Part> fluids) {
        var names = new ArrayList<String>();
        for (var p : items) {
            String probability = p.oddsLabel().isEmpty() ? "" : " " + p.oddsLabel();
            names.add(item(p).getString() + " ×" + p.amount() + probability);
        }
        for (var p : fluids) {
            String probability = p.oddsLabel().isEmpty() ? "" : " " + p.oddsLabel();
            names.add(
                    ProcessMenu.fluidName(p.id()).getString()
                            + " "
                            + p.amount()
                            + " mB"
                            + probability);
        }
        return String.join(" + ", names);
    }

    private ProcessMath.Forecast preview(Process p) {
        boolean now = p == menu.recipe(7);
        int heat = menu.value(now ? 14 : 9), pressure = menu.value(now ? 15 : 10);
        int activity =
                CatalystRule.find(p.catalyst()) != null
                        ? menu.value(now ? 16 : 11)
                        : ProcessMath.CATALYST_LIFE;
        return ProcessMath.forecast(p, new ProcessMath.Settings(heat, pressure), activity);
    }

    private Rect tank(int lane) {
        boolean inlet = lane < FluidBank.OUTPUT;
        int column = lane % FluidBank.OUTPUT;
        int count = inlet ? menu.layout.inputFluids() : menu.layout.outputFluids();
        if (column >= count) return null;
        int items = inlet ? menu.layout.inputItems() : menu.layout.outputItems();
        int center = inlet ? ProcessMenu.IN_X : ProcessMenu.OUT_X;
        return new Rect(center - 8 + 18 * column - 9 * (count - 1), items == 0 ? 45 : 27, 16, 48);
    }

    private boolean tankLocked(int lane) {
        return !menu.recovering
                && menu.layout.tankUpgrade()
                && !menu.expanded()
                && lane % FluidBank.OUTPUT >= 2;
    }

    private int hitTank(int x, int y) {
        for (int i = 0; i < FluidBank.SIZE; i++) {
            Rect area = tank(i);
            if (area != null && area.contains(x, y)) return i;
        }
        return -1;
    }

    private void paintTanks(PanelCanvas c, int mx, int my) {
        for (int i = 0; i < FluidBank.SIZE; i++) {
            Rect area = tank(i);
            if (area == null) continue;
            int x = area.x, y = area.y;
            c.blit(POOL, x, y, 31, 25, 17, 49);
            if (tankLocked(i)) {
                c.blit(POOL, x + 1, y + 1, 34, 210, 14, 46);
                continue;
            }
            int id = menu.value(18 + 2 * i), volume = menu.value(19 + 2 * i);
            if (id > 0 && volume > 0) {
                int height =
                        Math.min(44, Math.max(1, Math.round(44f * volume / FluidBank.CAPACITY)));
                c.fluid(id, x + 2, y + 46 - height, 12, height);
            }
            c.blit(POOL, x + 2, y + 2, 20, 210, 12, 44);
            if (area.contains(mx, my)) c.fill(x + 2, y + 2, x + 14, y + 46, 0x30ffffff);
        }
    }

    private void paintSlots(PanelCanvas c) {
        for (int i = 0; i < ProcessNode.SIZE; i++) {
            if (!menu.present(i)) continue;
            int x = menu.slotX(i), y = menu.slotY(i);
            if (!menu.active(i)) c.blit(POOL, x - 1, y - 1, 0, 210, 18, 18);
            else if (i == ProcessNode.BATTERY) c.blit(POOL, x - 1, y - 1, 7, 91, 18, 18);
            else if (i == ProcessNode.TANK_UPGRADE || i == ProcessNode.TRAY_UPGRADE)
                c.blit(POOL, x - 1, y - 1, 207, 26, 18, 18);
            else c.slot(x, y);
        }
    }

    private void power(PanelCanvas c) {
        // Unlit bolt and recessed gauge, without the pool's magnetic stirring indicator.
        c.blit(POOL, POWER.x, POWER.y, 7, 25, POWER.w, POWER.h);
        int energy = menu.full(0);
        if (energy > 0) {
            float ratio = Math.min(1, energy / (float) ProcessNode.CAPACITY);
            int bolt = Math.max(1, Math.round(14 * ratio));
            c.blit("common", 9, 50 - bolt, 115, 79 - bolt, 14, bolt);
            int height = Math.max(1, Math.round(21 * ratio));
            c.fill(13, 76 - height, 19, 76, 0xffd64526);
            c.fill(14, 76 - height, 16, 76, 0xfff49a30);
        }
        for (int y = 59; y < 76; y += 4) c.fill(13, y, 19, y + 1, 0x5510161e);
    }

    private void caption(PanelCanvas c, int slot, String key) {
        if (menu.present(slot)) c.fittedText(tr(key), menu.slotX(slot) + 8, 64, 28, INK);
    }

    private boolean controls() {
        return menu.layout.controls() && !menu.recovering;
    }

    private void console(PanelCanvas c, int mx, int my) {
        // Preserve both edges of the pool's brushed center console at this wider pitch.
        c.blit(POOL, 99, 25, 89, 25, 44, 89);
        c.blit(POOL, MID, 25, 99, 25, 44, 89);
        int state = menu.value(8);
        int color = state == ProcessNode.RUNNING ? GREEN : state == ProcessNode.IDLE ? LCD : AMBER;
        new Rect(101, 17, 84, 26).readout(c, false, false);
        STATUS_LINE.label(c, status(), color);
        ENERGY_LINE.label(c, text(String.format(Locale.ROOT, "%,d FE", menu.full(0))), LCD);
        int max = menu.full(4), progress = menu.full(2);
        if (menu.layout.catalyst() || menu.layout.trayUpgrade() || menu.layout.tankUpgrade()) {
            caption(c, ProcessNode.TANK_UPGRADE, "tank");
            caption(c, ProcessNode.CATALYST, "catalyst");
            caption(c, ProcessNode.TRAY_UPGRADE, "tray");
        } else {
            int factor = menu.value(12);
            c.fittedText(factor > 1 ? tr("boost", factor) : tr("batch"), MID, 48, 78, INK);
            c.fittedText(text(progress + " / " + max), MID, 62, 78, TEAL);
        }
        boolean paused = menu.value(13) != 0;
        boolean canPick = !menu.recipes.isEmpty();
        boolean hover = canPick && PROGRESS.contains(mx, my);
        c.blit(POOL, PROGRESS.x, PROGRESS.y, paused ? 100 : hover ? 124 : 52, 210, 22, 15);
        if (max > 0 && progress > 0 && !paused) {
            int filled = Math.min(22, Math.max(1, Math.round(22f * progress / max)));
            c.blit(POOL, PROGRESS.x, PROGRESS.y, 76, 210, filled, 15);
        }
        long percent = max > 0 ? Math.min(100, 100L * progress / max) : 0;
        c.fittedText(text(percent + "%"), 157, 79, 38, INK);
        if (controls()) {
            int heat = menu.value(9), pressure = menu.value(10);
            HEAT.button(c, tr("heat", heat == 0 ? "A" : Integer.toString(heat)), mx, my);
            PRESSURE.button(
                    c, tr("pressure", pressure == 0 ? "A" : Integer.toString(pressure)), mx, my);
        } else if (canPick) {
            PICK.button(c, tr("browse"), mx, my);
        }
    }

    private Component help() {
        if (menu.recovering) return tr(menu.value(34) != 0 ? "profile_cancel" : "profile_reclaim");
        if (!menu.recipes.isEmpty()) return tr("recipe_hint");
        if (MachineLayout.FIELD_EQUIPMENT.contains(menu.name)) return tr(menu.name + "_help");
        return tr("profile_empty");
    }

    private void selection(PanelCanvas c, int mx, int my, Process p) {
        boolean paused = menu.value(13) != 0;
        boolean canPick = !menu.recipes.isEmpty();
        if (canPick) {
            PREV.button(c, text("<"), mx, my);
            AUTO.button(c, tr("auto"), mx, my);
            NEXT.button(c, text(">"), mx, my);
        }
        PAUSE.button(c, tr(paused ? "resume" : "pause"), mx, my);
        if (paused) CANCEL.button(c, tr("cancel"), mx, my);
        Rect product = canPick ? PRODUCT : new Rect(8, 115, 208, 14);
        Rect equation = new Rect(8, 130, paused ? 208 : 252, 14);
        product.readout(c, false, canPick && product.contains(mx, my));
        equation.readout(c, false, false);
        if (p == null) {
            product.label(c, canPick ? tr("auto_hint") : status(), TEXT);
            equation.label(c, help(), LCD);
            return;
        }
        var next = preview(p);
        String prefix = menu.value(6) == 0 ? "" : menu.value(6) + "/" + menu.recipes.size() + "  ";
        Component result = text(prefix + parts(next.items(), next.fluids()));
        // Keep the primary yield legible. The arrow and output heading show every product.
        if (font.width(result) > PRODUCT.w * 1.25
                && next.items().size() + next.fluids().size() > 1) {
            String first =
                    next.items().isEmpty()
                            ? parts(List.of(), next.fluids().subList(0, 1))
                            : parts(next.items().subList(0, 1), List.of());
            result = text(prefix + first + " …");
        }
        product.label(c, result, TEXT);
        String summary = p.equation().isBlank() ? parts(p.itemsIn(), p.fluidsIn()) : p.equation();
        equation.label(c, text(summary), LCD);
    }

    private void telemetry(PanelCanvas c, Process p) {
        var forecast = p == null ? null : preview(p);
        int multiplier = Math.max(1, menu.value(12));
        int time = forecast == null ? 0 : (forecast.ticks() + multiplier - 1) / multiplier;
        meter(
                c,
                28,
                154,
                tr("speed"),
                time == 0 ? "—" : String.format(Locale.ROOT, "%.1f", 1200.0 / time));
        meter(c, 28, 192, tr("ticks"), time == 0 ? "—" : time + " t");
        meter(
                c,
                240,
                154,
                text("FE/t"),
                forecast == null ? "—" : Long.toString((long) forecast.fe() * multiplier));
        if (menu.layout.catalyst() && !menu.getSlot(ProcessNode.CATALYST).getItem().isEmpty()) {
            String id = Chemiera.itemId(menu.getSlot(ProcessNode.CATALYST).getItem());
            String value =
                    CatalystRule.isSpent(id)
                            ? "0%"
                            : CatalystRule.find(id) != null
                                    ? Math.max(1, menu.value(11) * 100 / ProcessMath.CATALYST_LIFE)
                                            + "%"
                                    : "∞";
            meter(c, 240, 192, tr("activity"), value);
        } else meter(c, 240, 192, tr("scale"), "×" + menu.value(12));
    }

    private static void meter(PanelCanvas c, int x, int y, Component title, String value) {
        c.fittedText(title, x, y, 38, INK);
        Rect box = new Rect(x - 20, y + 11, 40, 15);
        box.readout(c, false, false);
        box.label(c, text(value), LCD);
    }

    private static Component primary(List<Part> items, List<Part> fluids) {
        int other = items.size() + fluids.size() - 1;
        var name =
                !items.isEmpty() ? item(items.get(0)) : ProcessMenu.fluidName(fluids.get(0).id());
        return other <= 0 ? name : name.copy().append(" +" + other);
    }

    private void browser(PanelCanvas c, int mx, int my) {
        c.frame(26, 15, 237, 131);
        PAGE_PREV.button(c, text("<"), mx, my);
        Rect page = new Rect(50, 20, 33, 14);
        page.readout(c, false, false);
        page.label(c, text(menu.page() + "/" + menu.pages()), LCD);
        PAGE_NEXT.button(c, text(">"), mx, my);
        c.fittedText(tr("browse"), 139, 23, 72, INK);
        PAGE_AUTO.button(c, tr("auto"), mx, my);
        PAGE_CLOSE.button(c, tr("close"), mx, my);
        for (int row = 0; row < ProcessMenu.PAGE_SIZE; row++) {
            int n = menu.rowIndex(row);
            if (n >= menu.recipes.size()) break;
            var p = menu.recipes.get(n);
            int y = ROW_Y + ROW_H * row;
            boolean selected = menu.value(6) == n + 1;
            Rect line = new Rect(ROWS.x, y, ROWS.w, ROW_H);
            line.readout(c, selected, line.contains(mx, my));
            c.fittedText(text(Integer.toString(n + 1)), 44, y + 3, 18, selected ? GREEN : LCD);
            c.fittedText(primary(p.itemsIn(), p.fluidsIn()), 97, y + 3, 83, TEXT);
            c.fittedText(text(p.catalyst().isEmpty() ? "→" : "◆→"), 150, y + 3, 20, AMBER);
            c.fittedText(primary(p.itemsOut(), p.fluidsOut()), 208, y + 3, 91, LCD);
        }
    }

    @Override
    protected void paint(PanelCanvas canvas) {
        paint(canvas, -1, -1);
    }

    @Override
    protected void paint(PanelCanvas c, int mx, int my) {
        c.frame(0, 0, ProcessMenu.WIDTH, ProcessMenu.HEIGHT);
        c.fittedText(
                menu.name.contains(":") ? MachineRules.title(menu.name) : title,
                ProcessMenu.WIDTH / 2,
                6,
                220,
                INK);
        if (MachineRules.supported(menu.name)) c.text(text("↻"), 251, 6, TEAL, true);
        c.blit("infobutton", INFO.x, INFO.y, 0, 0, INFO.w, INFO.h);
        power(c);
        Process p = view();
        if (menu.page() > 0) browser(c, mx, my);
        else {
            INPUT_LABEL.label(c, tr("input"), INK);
            OUTPUT_LABEL.label(c, tr("output"), INK);
            console(c, mx, my);
            paintTanks(c, mx, my);
            selection(c, mx, my, p);
        }
        paintSlots(c);
        c.fill(7, 146, ProcessMenu.WIDTH - 7, 147, 0xff6b7786);
        c.fill(7, 147, ProcessMenu.WIDTH - 7, 148, 0xffd6dee6);
        c.inventory(ProcessMenu.PLAYER_X, ProcessMenu.PLAYER_Y, ProcessMenu.HOTBAR_Y);
        telemetry(c, p);
    }

    @Override
    protected int actionAt(int x, int y, int button) {
        if (menu.page() > 0) {
            if (PAGE_PREV.contains(x, y)) return 10;
            if (PAGE_NEXT.contains(x, y)) return 11;
            if (PAGE_AUTO.contains(x, y)) return 12;
            if (PAGE_CLOSE.contains(x, y)) return 13;
            if (ROWS.contains(x, y)) {
                int row = (y - ROW_Y) / ROW_H;
                if (menu.rowIndex(row) < menu.recipes.size()) return menu.rowButton(row);
            }
            return -1;
        }
        if (PAUSE.contains(x, y)) return 0;
        if (menu.value(13) != 0 && CANCEL.contains(x, y)) return 6;
        if (!menu.recipes.isEmpty()) {
            if (PRODUCT.contains(x, y)
                    || PROGRESS.contains(x, y)
                    || !controls() && PICK.contains(x, y)) return 9;
            if (AUTO.contains(x, y)) return 1;
            if (PREV.contains(x, y)) return button == 1 ? 7 : 2;
            if (NEXT.contains(x, y)) return button == 1 ? 8 : 3;
        }
        if (controls()) {
            if (HEAT.contains(x, y)) return 4;
            if (PRESSURE.contains(x, y)) return 5;
        }
        int i = hitTank(x, y);
        if (i >= 0 && !tankLocked(i)) return 20 + i;
        return -1;
    }

    private Component slotTip(int x, int y) {
        for (int i = 0; i < ProcessNode.SIZE; i++) {
            if (!menu.present(i)
                    || !new Rect(menu.slotX(i) - 1, menu.slotY(i) - 1, 18, 18).contains(x, y))
                continue;
            if (!menu.active(i)) return tr("tray_upgrade");
            return switch (i) {
                case ProcessNode.BATTERY -> tr("battery");
                case ProcessNode.TANK_UPGRADE -> tr("tank_upgrade");
                case ProcessNode.TRAY_UPGRADE -> tr("tray_upgrade");
                case ProcessNode.CATALYST -> tr("catalyst");
                default -> tr(i < ProcessNode.OUTPUT ? "input" : "output");
            };
        }
        return null;
    }

    @Override
    protected Component tooltipAt(int x, int y) {
        // Keep the initial readings visible until the player actually hovers a control.
        if (!pointerMoved) {
            if (openingX == Integer.MIN_VALUE) {
                openingX = x;
                openingY = y;
            }
            if (openingX == x && openingY == y) return null;
            pointerMoved = true;
        }
        if (INFO.contains(x, y) || POWER.contains(x, y))
            return text(menu.full(0) + " / " + ProcessNode.CAPACITY + " FE");
        if (MachineRules.supported(menu.name) && y >= 5 && y < 15 && x >= 8 && x < 260)
            return tr("profile_help", menu.name.contains(":") ? menu.name : "chera:" + menu.name);
        Component slot = slotTip(x, y);
        if (slot != null) return slot;
        var p = view();
        if (p != null && y >= 150 && y < 226) {
            if (x >= 220 && x < 260) return text(preview(p).total() + " FE");
            if (x >= 8 && x < 48) return tr("rate");
        }
        if (menu.page() > 0) {
            if (!ROWS.contains(x, y)) return null;
            int n = menu.rowIndex((y - ROW_Y) / ROW_H);
            if (n >= menu.recipes.size()) return null;
            var recipe = menu.recipes.get(n);
            if (x >= 161) return text(parts(recipe.itemsOut(), recipe.fluidsOut()));
            if (x >= 139 && !recipe.catalyst().isEmpty())
                return ProcessText.catalyst(recipe.catalyst());
            return text(parts(recipe.itemsIn(), recipe.fluidsIn()));
        }
        int lane = hitTank(x, y);
        if (lane >= 0) {
            if (tankLocked(lane)) return tr("tank_upgrade");
            int id = menu.value(18 + 2 * lane), amount = menu.value(19 + 2 * lane);
            return tr(
                    "volume",
                    ProcessMenu.fluidName(Machines.fluidKey(id)),
                    amount,
                    FluidBank.CAPACITY);
        }
        if (ENERGY_LINE.contains(x, y))
            return text(menu.full(0) + " / " + ProcessNode.CAPACITY + " FE");
        if (STATUS_LINE.contains(x, y)) return status();
        if (controls() && (HEAT.contains(x, y) || PRESSURE.contains(x, y))) return tr("adjust");
        if (!menu.recipes.isEmpty()
                && (PREV.contains(x, y) || AUTO.contains(x, y) || NEXT.contains(x, y)))
            return tr("recipe_hint");
        if (CANCEL.contains(x, y) && menu.value(13) > 0) return tr("cancel_hint");
        if ((PRODUCT.contains(x, y) || INPUT_LABEL.contains(x, y)) && !menu.recipes.isEmpty()) {
            if (p == null) return tr("browse");
            String cat =
                    p.catalyst().isEmpty()
                            ? ""
                            : "  +  " + Chemiera.stack(p.catalyst(), 1).getHoverName().getString();
            return text(parts(p.itemsIn(), p.fluidsIn()) + cat);
        }
        if (PROGRESS.contains(x, y) || OUTPUT_LABEL.contains(x, y)) {
            if (p == null) return menu.recipes.isEmpty() ? status() : tr("browse");
            var next = preview(p);
            return text(parts(next.items(), next.fluids()));
        }
        if (x >= 8 && x < (menu.value(13) == 0 ? 260 : 216) && y >= 130 && y < 144) {
            if (p == null) return help();
            return p.note().isBlank() ? text(p.equation()) : ProcessText.note(p);
        }
        return null;
    }
}
