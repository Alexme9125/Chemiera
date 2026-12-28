package com.chemiera.chera.machine;

import static com.chemiera.chera.machine.WorkshopUtilities.*;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.ProcessText;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.ProcessScreen.Rect;
import com.machinera.mhera.gui.PanelCanvas;
import net.minecraft.network.chat.Component;

/** The common machine frame, gauge and access controls surround these dedicated readouts. */
final class DispatchPanel {
    private DispatchPanel() {}

    private static final int LCD = 0xff8de6ee, AMBER = 0xffe8b236, INK = 0xff323b48;
    private static final Rect STATUS = new Rect(33, 17, 126, 15);
    private static final Rect ENERGY = new Rect(161, 17, 98, 15);
    private static final Rect DETAIL = new Rect(8, 130, 252, 14);
    private static final Rect PERMIT = new Rect(141, 35, 118, 17);
    private static final Rect PRODUCT = new Rect(33, 35, 106, 17);
    private static final Rect[] ORDER = {
        new Rect(33, 95, 40, 15),
        new Rect(75, 95, 40, 15),
        new Rect(117, 95, 48, 15),
        new Rect(167, 95, 92, 15),
        new Rect(8, 115, 208, 14)
    };
    private static final Rect[] STOP = {
        new Rect(8, 115, 68, 14), new Rect(78, 115, 68, 14), new Rect(148, 115, 68, 14)
    };
    private static final Rect[] CAB = {
        new Rect(33, 76, 72, 16),
        new Rect(107, 76, 72, 16),
        new Rect(181, 76, 78, 16),
        new Rect(33, 95, 137, 16),
        new Rect(172, 95, 87, 16)
    };
    private static final Rect[] SET = {
        new Rect(33, 95, 72, 16), new Rect(107, 95, 72, 16), new Rect(181, 95, 78, 16)
    };

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.chera.dispatch." + key, args);
    }

    private static Component label(String text) {
        return Component.literal(text);
    }

    private static void lcd(PanelCanvas c, Rect box, Component line, int ink) {
        box.readout(c, false, false);
        box.label(c, line, ink);
    }

    private static Catalog.Process process(ProcessMenu menu, int field) {
        int index = menu.value(field) - 1;
        var list = Catalog.processes();
        return index < 0 || index >= list.size() ? null : list.get(index);
    }

    private static Component product(ProcessMenu menu) {
        var recipe = process(menu, 32);
        if (recipe == null) return tr("choose");
        boolean liquid = (menu.value(24) & 1) != 0;
        int index = menu.value(24) >>> 1;
        var outputs = liquid ? recipe.fluidsOut() : recipe.itemsOut();
        if (index >= outputs.size()) return tr("choose");
        String id = outputs.get(index).id();
        return liquid ? ProcessMenu.fluidName(id) : Chemiera.stack(id, 1).getHoverName();
    }

    private static Component recipeName(Catalog.Process recipe) {
        return Component.translatable(
                "wiki.chera.process." + recipe.id().replace(':', '.').replace('/', '.'));
    }

    static void paint(ProcessMenu m, PanelCanvas c, int mx, int my) {
        int status = m.value(20), mode = m.value(21);
        boolean paused = m.value(13) != 0;
        lcd(
                c,
                STATUS,
                tr("state_" + status),
                status == 0 || status == WorkshopControl.WORKING ? LCD : AMBER);
        lcd(c, ENERGY, label(m.full(0) + " FE"), LCD);
        boolean controller = m.name.equals(WorkshopControl.CONTROLLER);
        if (controller) {
            boolean liquid = (m.value(24) & 1) != 0;
            String unit = liquid ? " mB" : "";
            var allowed = process(m, 32);
            if (allowed == null) lcd(c, new Rect(33, 35, 226, 17), product(m), LCD);
            else {
                PRODUCT.button(c, product(m).copy().append(" ›"), mx, my);
                PERMIT.button(c, recipeName(allowed).copy().append(" ›"), mx, my);
            }
            new Rect(33, 54, 226, 15)
                    .label(c, tr("queue", m.value(22) + unit, m.value(23) + unit), INK);
            new Rect(33, 70, 226, 17)
                    .label(
                            c,
                            tr(
                                    "routing",
                                    m.value(25),
                                    m.value(29),
                                    tr(m.value(31) == 1 ? "online" : "offline")),
                            INK);
            ORDER[0].button(c, label(liquid ? "−100" : "−1"), mx, my);
            ORDER[1].button(c, label(liquid ? "+100" : "+1"), mx, my);
            ORDER[2].button(c, label(liquid ? "+1000" : "+16"), mx, my);
            ORDER[3].button(c, tr("policy_" + mode), mx, my);
            if (paused) {
                STOP[0].button(c, tr("clear_way"), mx, my);
                STOP[1].button(c, tr("reset"), mx, my);
                STOP[2].button(c, tr("cancel"), mx, my);
            } else ORDER[4].button(c, tr("submit"), mx, my);
            var next = process(m, 33);
            lcd(
                    c,
                    DETAIL,
                    next == null || m.value(23) == 0
                            ? tr("controller_help")
                            : tr("next", recipeName(next), m.value(28)),
                    LCD);
            return;
        }
        switch (m.name) {
            case CABINET -> {
                lcd(c, new Rect(33, 37, 226, 16), tr("supply", m.value(32)), LCD);
                new Rect(33, 55, 226, 16)
                        .label(
                                c,
                                m.value(25) == 0
                                        ? tr("local")
                                        : tr("override", tr("side_" + (m.value(25) - 1))),
                                INK);
                CAB[0].button(c, tr("branch", tr("side_" + m.value(22))), mx, my);
                CAB[1].button(c, tr("rank", m.value(23)), mx, my);
                CAB[2].button(c, label(m.value(24) + " FE/t"), mx, my);
                CAB[3].button(c, tr("switch_" + mode), mx, my);
                CAB[4].button(c, tr("priority", tr("side_" + m.value(33))), mx, my);
            }
            case METER -> {
                String units =
                        switch (mode) {
                            case 0 -> " FE";
                            case 1 -> " mB";
                            default -> " mB/s";
                        };
                lcd(c, new Rect(33, 41, 226, 18), label(m.full(28) + units), LCD);
                new Rect(33, 66, 226, 16).label(c, tr("meter_reading", m.value(30) + "%"), INK);
                SET[0].button(c, tr("side_" + m.value(22)), mx, my);
                SET[1].button(c, tr("meter_" + mode), mx, my);
                SET[2].button(c, tr("minimum", m.value(23) + "%"), mx, my);
            }
            case VALVE -> {
                lcd(c, new Rect(83, 47, 120, 17), label(m.full(28) + " mB/s"), LCD);
                new Rect(83, 67, 120, 17).label(c, tr("throughput"), INK);
                SET[0].button(c, label(m.value(23) + " mB"), mx, my);
                SET[1].button(c, tr("reserve", m.value(24)), mx, my);
                SET[2].button(c, tr("release"), mx, my);
            }
            case STATION -> {
                lcd(c, new Rect(83, 47, 120, 17), label(m.value(32) + " FE/t"), LCD);
                lcd(c, new Rect(83, 67, 120, 17), label(m.value(31) + " mB/t"), LCD);
                SET[0].button(c, tr("service_" + mode), mx, my);
                SET[1].button(c, tr("release"), mx, my);
            }
        }
        lcd(c, new Rect(8, 115, 208, 14), tr(m.name + "_hint"), LCD);
        lcd(c, DETAIL, tr(m.name + "_help"), LCD);
    }

    static void telemetry(ProcessMenu m, PanelCanvas canvas) {
        if (m.name.equals(WorkshopControl.CONTROLLER)) {
            ProcessScreen.meter(canvas, 28, 154, tr("batches"), Integer.toString(m.value(28)));
            ProcessScreen.meter(canvas, 28, 192, tr("due"), Integer.toString(m.value(23)));
            ProcessScreen.meter(canvas, 240, 154, tr("sources"), Integer.toString(m.value(29)));
            ProcessScreen.meter(canvas, 240, 192, tr("en_route"), Integer.toString(m.value(30)));
        } else {
            ProcessScreen.meter(canvas, 28, 154, label("FE"), Integer.toString(m.full(0)));
            ProcessScreen.meter(
                    canvas, 240, 154, tr("state"), tr("state_" + m.value(20)).getString());
        }
    }

    static int action(ProcessMenu m, int x, int y) {
        boolean order = m.name.equals(WorkshopControl.CONTROLLER);
        if (order && m.value(25) > 0 && PERMIT.contains(x, y)) return 36;
        if (order && m.value(25) > 0 && PRODUCT.contains(x, y)) return 37;
        boolean paused = order && m.value(13) != 0;
        if (paused) for (int i = 0; i < STOP.length; ++i) if (STOP[i].contains(x, y)) return 33 + i;
        Rect[] keys = order ? ORDER : m.name.equals(CABINET) ? CAB : SET;
        int count = paused ? 4 : m.name.equals(STATION) ? 2 : keys.length;
        for (int i = 0; i < count; ++i) if (keys[i].contains(x, y)) return 28 + i;
        return -1;
    }

    static Component tip(ProcessMenu m, int x, int y) {
        if (STATUS.contains(x, y)) return tr("state_" + m.value(20));
        if (ENERGY.contains(x, y)) return label(m.full(0) + " / " + ProcessNode.CAPACITY + " FE");
        if (x < 8 || x >= 260 || y < 35 || y >= 145) return null;
        if (!m.name.equals(WorkshopControl.CONTROLLER)) return tr(m.name + "_help");
        if (m.value(25) > 0 && PERMIT.contains(x, y)) return tr("permissions");
        if (m.value(25) > 0 && PRODUCT.contains(x, y)) return tr("products");
        if (m.value(13) != 0 && y >= 112 && y < 130) return tr("paused_help");
        var recipe = process(m, 33);
        if (DETAIL.contains(x, y) && recipe != null) return ProcessText.note(recipe);
        return tr("controller_help");
    }
}
