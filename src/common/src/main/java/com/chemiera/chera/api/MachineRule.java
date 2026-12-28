package com.chemiera.chera.api;

import com.chemiera.chera.machine.MachineLayout;
import java.util.Map;

/** A selectable process controller configuration. No blocks or items are registered on reload. */
public record MachineRule(
        String id, MachineLayout layout, String icon, String translation, String name) {
    /** Profiles reuse the existing catalytic pool's inventory, power and access controls. */
    public static final String FRAME = "chera:catalytic_pool";

    /** Native machines have fixed layouts and never depend on an installed profile pack. */
    public static Map<String, Map<String, String>> defaults() {
        return Map.of();
    }

    /** Parses a namespaced Java or data-pack definition against the physical storage limits. */
    public static MachineRule parse(String id, RuleFields fields) {
        RuleFields.resource(id);
        if (id.startsWith("chera:") && MachineLayout.builtin(id.substring(6)) != null)
            throw new IllegalArgumentException("Reserved Chemiera machine " + id);
        var layout =
                new MachineLayout(
                        fields.integer("input_items", 0, 0, 6),
                        fields.integer("input_fluids", 0, 0, 4),
                        fields.integer("output_items", 0, 0, 6),
                        fields.integer("output_fluids", 0, 0, 4),
                        fields.bool("catalyst", false),
                        fields.bool("controls", false),
                        fields.bool("expandable", false));
        var icon = fields.material("icon", FRAME);
        var translation =
                fields.text("translation", "machine." + id.replace(':', '.').replace('/', '.'));
        var name = fields.text("name", id);
        if (translation.length() > 180 || !translation.matches("[a-zA-Z0-9_.-]+"))
            throw new IllegalArgumentException("Invalid machine translation " + id);
        if (name.isBlank() || name.length() > 160 || name.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid machine name " + id);
        return new MachineRule(id, layout, icon, translation, name);
    }
}
