package com.chemiera.chera.machine;

import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.MachineRule;
import java.util.List;
import java.util.Map;

/** Maximum independent process lanes. Catalyst and upgrade slots are never counted as reagents. */
public record MachineLayout(
        int inputItems,
        int inputFluids,
        int outputItems,
        int outputFluids,
        boolean catalyst,
        boolean controls,
        boolean expandable) {
    /** Verifies both sides of the controller before any inventory is exposed. */
    public MachineLayout {
        if (inputItems < 0
                || inputItems > 6
                || outputItems < 0
                || outputItems > 6
                || inputFluids < 0
                || inputFluids > 4
                || outputFluids < 0
                || outputFluids > 4
                || inputItems + inputFluids == 0
                || outputItems + outputFluids == 0)
            throw new IllegalArgumentException(
                    "A machine needs 1 to 6 item or 1 to 4 fluid lanes on each side");
    }

    /** A fixed layout without optional components. */
    public MachineLayout(int inputItems, int inputFluids, int outputItems, int outputFluids) {
        this(inputItems, inputFluids, outputItems, outputFluids, false, false, false);
    }

    /** A fluid lane holds eight buckets, as in Machinera's chemical pool. */
    public static final int CAPACITY = 8_000;

    /** The process queue is empty on these machines, whose state belongs to the reservoir. */
    public static final List<String> FIELD_EQUIPMENT =
            List.of("drilling_rig", "pumpjack", "smart_miner");

    /** Resolves native paths without initializing the rule registry during bootstrap. */
    public static MachineLayout of(String machine) {
        if (machine.indexOf(':') < 0) return of(machine, Map.of());
        return of(machine, Gameplay.current().machines());
    }

    /** Resolves an ID against a not-yet-published profile snapshot. */
    public static MachineLayout of(String machine, Map<String, MachineRule> profiles) {
        var fixed = builtin(machine);
        if (fixed != null) return fixed;
        var profile = profiles.get(machine);
        if (profile == null)
            throw new IllegalArgumentException("Unknown Chemiera machine " + machine);
        return profile.layout();
    }

    /** Returns a fixed layout for a built-in controller path, or null for custom machines. */
    public static MachineLayout builtin(String machine) {
        return switch (machine) {
            case "electronic_workbench", "consumer_assembler" -> new MachineLayout(6, 0, 1, 0);
            case "soldering_machine", "smart_assembler" -> new MachineLayout(4, 0, 1, 0);
            case "crystal_slicer", "discrete_fabricator" -> new MachineLayout(2, 1, 2, 0);
            case "cleanroom_controller" -> new MachineLayout(1, 0, 1, 0);
            case "lithographer" -> new MachineLayout(2, 2, 2, 0);
            case "wafer_processor" -> new MachineLayout(1, 2, 1, 1);
            case "chip_packager" -> new MachineLayout(3, 0, 1, 0);
            case "workshop_controller", "power_cabinet", "field_meter" ->
                    new MachineLayout(1, 0, 1, 0);
            case "metering_valve", "service_station" -> new MachineLayout(0, 1, 0, 1);
            case "pyrolyzer" -> new MachineLayout(1, 1, 4, 2);
            case "smart_miner" -> new MachineLayout(6, 0, 6, 1);
            case "trial_station" -> new MachineLayout(3, 1, 3, 1);
            case "molten_electrolyzer" -> new MachineLayout(1, 1, 4, 4);
            case "dissolver", "freezer" -> new MachineLayout(1, 1, 1, 1);
            case "slow_mill", "polymer_press" -> new MachineLayout(1, 0, 1, 0);
            case "crystallizer", "filter" -> new MachineLayout(0, 1, 1, 1);
            case "vacuum_still", "distillation_tower" -> new MachineLayout(0, 1, 0, 3);
            case "catalytic_pool" -> new MachineLayout(6, 3, 6, 3, true, true, true);
            case "drilling_rig", "pumpjack" -> new MachineLayout(2, 1, 2, 1);
            default -> null;
        };
    }

    /** Compatibility query for a fully equipped catalytic pool. */
    public boolean pool() {
        return catalyst && controls && expandable;
    }

    /** Whether there are additional solid lanes to unlock. */
    public boolean trayUpgrade() {
        return expandable && (inputItems > 4 || outputItems > 4);
    }

    /** Whether there are additional liquid lanes to unlock. */
    public boolean tankUpgrade() {
        return expandable && (inputFluids > 2 || outputFluids > 2);
    }

    /** Compact representation for menus and recovery after a pack is removed. */
    public int packed() {
        return inputItems
                | inputFluids << 3
                | outputItems << 6
                | outputFluids << 9
                | (catalyst ? 4096 : 0)
                | (controls ? 8192 : 0)
                | (expandable ? 16384 : 0);
    }

    /** Decodes a saved shape without consulting a possibly changed profile registry. */
    public static MachineLayout unpack(int bits) {
        if ((bits & ~32767) != 0)
            throw new IllegalArgumentException("Unexpected machine layout flags");
        return new MachineLayout(
                bits & 7,
                (bits >> 3) & 7,
                (bits >> 6) & 7,
                (bits >> 9) & 7,
                (bits & 4096) != 0,
                (bits & 8192) != 0,
                (bits & 16384) != 0);
    }

    /** Number of input item slots after fitting a tray upgrade. */
    public int inputItems(boolean tray) {
        return expandable && !tray ? Math.min(4, inputItems) : inputItems;
    }

    /** Number of output item slots after fitting a tray upgrade. */
    public int outputItems(boolean tray) {
        return expandable && !tray ? Math.min(4, outputItems) : outputItems;
    }

    /** Number of usable inlet tanks after fitting a reservoir upgrade. */
    public int inputFluids(boolean expansion) {
        return expandable && !expansion ? Math.min(2, inputFluids) : inputFluids;
    }

    /** Number of usable outlet tanks after fitting a reservoir upgrade. */
    public int outputFluids(boolean expansion) {
        return expandable && !expansion ? Math.min(2, outputFluids) : outputFluids;
    }
}
