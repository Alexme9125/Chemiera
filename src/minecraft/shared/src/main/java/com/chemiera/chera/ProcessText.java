package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import net.minecraft.network.chat.Component;

/** Use a bundled translation only while it still describes the current definition. */
public final class ProcessText {
    private ProcessText() {}

    /** Shows the same wear and regeneration details as the active server-side rule. */
    public static Component catalyst(String item) {
        var title = Chemiera.stack(item, 1).getHoverName();
        var rule = com.chemiera.chera.api.CatalystRule.find(item);
        if (rule == null) return title;
        var tip =
                Component.translatable(
                        "gui.chera.catalyst_life",
                        title,
                        rule.batches(),
                        Chemiera.stack(rule.spent(), 1).getHoverName());
        var process = rule.regenerationProcess();
        if (process != null)
            tip.append(
                    Component.translatable(
                            "gui.chera.catalyst_restore",
                            com.chemiera.chera.machine.MachineRules.title(process.machine()),
                            process.ticks()));
        return tip;
    }

    /** Returns the translated built-in explanation or the replacement author's supplied text. */
    public static Component note(Catalog.Process process) {
        var original = Catalog.builtin(process.id());
        if (original != null && original.note().equals(process.note()))
            return Component.translatable("guide.chera.note." + process.id());
        return Component.literal(process.note());
    }
}
