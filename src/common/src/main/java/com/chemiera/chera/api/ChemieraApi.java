package com.chemiera.chera.api;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.machine.Fabrication;
import com.chemiera.chera.machine.MachineLayout;
import com.chemiera.chera.sync.ProcessWire;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Loader-neutral entry point for process providers. Register after declaring your content, or
 * update on the logical server thread. Data packs have final say over all Java defaults. Lookups
 * remain available through {@link Catalog#process(String)} and {@link Catalog#processes()}.
 */
public final class ChemieraApi {
    /** The handbook's stable group names, in display order. */
    public static final List<String> GROUPS =
            List.of(
                    "biomass",
                    "salts",
                    "inorganic",
                    "nitrogen",
                    "aluminium",
                    "mineral",
                    "specialty",
                    "coal",
                    "oils",
                    "petroleum",
                    "organic",
                    "polymer",
                    "electronics");

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern LOCAL = Pattern.compile("[a-z0-9_]+");

    private ChemieraApi() {}

    /** Canonical storage key. Historical built-ins keep their existing bare save IDs. */
    public static String key(String id) {
        Objects.requireNonNull(id);
        if (id.startsWith("chera:") && LOCAL.matcher(id.substring(6)).matches())
            id = id.substring(6);
        if (id.length() > 160
                || !(LOCAL.matcher(id).matches() || ID.matcher(id).matches())
                || id.contains("..")
                || id.contains(":/")
                || id.contains("//")
                || id.endsWith("/")) throw new IllegalArgumentException("Invalid process ID " + id);
        return id;
    }

    /** Makes a process under its stable key without changing any ingredient or display field. */
    public static Process withId(Process p, String id) {
        id = key(id);
        if (p.id().equals(id)) return p;
        return new Process(
                id,
                p.machine(),
                p.itemsIn(),
                p.fluidsIn(),
                p.itemsOut(),
                p.fluidsOut(),
                p.catalyst(),
                p.ticks(),
                p.fe(),
                p.heat(),
                p.pressure(),
                p.group(),
                p.equation(),
                p.note(),
                p.eco());
    }

    /**
     * Checks fields, maximum physical slots, and handbook compatibility without loading Minecraft.
     */
    public static void validate(Process p) {
        String id = key(p.id());
        if (!id.equals(p.id())
                || !GROUPS.contains(p.group())
                || MachineLayout.FIELD_EQUIPMENT.contains(p.machine())
                || !validProgram(p.machine(), id)
                || p.ticks() > 1_000_000
                || p.fe() > 1_000_000
                || p.equation().length() > 512
                || p.note().length() > 1024)
            throw new IllegalArgumentException("Invalid process metadata " + id);
        var layout = MachineLayout.of(p.machine());
        if (p.itemsIn().size() > layout.inputItems()
                || p.itemsOut().size() > layout.outputItems()
                || p.fluidsIn().size() > layout.inputFluids()
                || p.fluidsOut().size() > layout.outputFluids())
            throw new IllegalArgumentException(
                    "Slot limit exceeded on " + p.machine() + " for " + id);
        if ((!layout.catalyst() && !p.catalyst().isEmpty())
                || (!layout.controls() && (p.heat() != 0 || p.pressure() != 0)))
            throw new IllegalArgumentException("Unsupported catalyst or controls for " + id);
        if (!p.catalyst().isEmpty()) material(p.catalyst(), id);
        for (var lane : List.of(p.itemsIn(), p.itemsOut(), p.fluidsIn(), p.fluidsOut()))
            for (Part part : lane) material(part.id(), id);
    }

    // Some blocks use their own tick loop. Drawing-based assembly needs a persistent,
    // known design slot: an arbitrary process ID must never silently skip hand soldering.
    private static boolean validProgram(String machine, String id) {
        return switch (machine) {
            case "workshop_controller",
                    "field_meter",
                    "power_cabinet",
                    "metering_valve",
                    "service_station",
                    "cleanroom_controller",
                    "smart_miner" ->
                    false;
            case "electronic_workbench", "soldering_machine", "smart_assembler" ->
                    (machine.equals("electronic_workbench")
                                    && id.startsWith("prototype_")
                                    && Fabrication.CHIPS.contains(
                                            id.substring("prototype_".length())))
                            || (id.startsWith(machine + "_")
                                    && Fabrication.DRAWINGS.contains(
                                            id.substring(machine.length() + 1)));
            default -> true;
        };
    }

    private static void material(String value, String id) {
        if (value.length() > 160
                || !ID.matcher(value).matches()
                || value.contains("..")
                || value.equals("minecraft:air")
                || value.equals("minecraft:empty"))
            throw new IllegalArgumentException("Invalid material " + value + " in " + id);
    }

    /** Scoped, single-use registration batch. A duplicate ID aborts the entire update. */
    public interface Registrar {
        /** Adds a recipe in your namespace. Bare IDs are resolved against the owner. */
        void add(Process recipe);

        /** Explicitly replaces an existing default with the same qualified ID. */
        void replace(Process recipe);

        /** Hides an existing recipe while this owner is installed. */
        void disable(String id);
    }

    /** Replaces this owner's entire contribution atomically. Use an empty batch to withdraw it. */
    public static void configure(String owner, Consumer<Registrar> writer) {
        checkOwner(owner);
        var batch = new Batch(owner);
        writer.accept(batch);
        Registry.install(owner, Map.copyOf(batch.actions), null);
    }

    static Gameplay.State gameplay() {
        return Registry.view().state();
    }

    static void installRules(
            String owner,
            java.util.function.BiConsumer<Gameplay.Registrar, Registrar> action,
            boolean processes) {
        checkOwner(owner);
        var rules = new Gameplay.Builder(owner);
        var batch = new Batch(owner);
        action.accept(rules, batch);
        Registry.install(
                owner, processes ? Map.copyOf(batch.actions) : null, Map.copyOf(rules.edits));
    }

    private static void checkOwner(String owner) {
        if (!NAMESPACE.matcher(owner).matches()
                || owner.equals("chera")
                || owner.equals("minecraft"))
            throw new IllegalArgumentException("Expected addon namespace: " + owner);
    }

    /**
     * Immutable set of active batches for this machine, with the same order as automatic selection.
     */
    public static List<Process> forMachine(String machine) {
        MachineLayout.of(machine);
        return Registry.view().machines().getOrDefault(machine, List.of());
    }

    private enum Action {
        ADD,
        REPLACE,
        DISABLE
    }

    private record Edit(Action action, Process recipe) {}

    private static final class Batch implements Registrar {
        private final String owner;
        private final Map<String, Edit> actions = new LinkedHashMap<>();

        Batch(String owner) {
            this.owner = owner;
        }

        private void put(String id, Edit action) {
            if (actions.putIfAbsent(id, action) != null)
                throw new IllegalArgumentException("Duplicate recipe " + id);
        }

        public void add(Process p) {
            String full = p.id().contains(":") ? p.id() : owner + ":" + p.id();
            if (!full.startsWith(owner + ":"))
                throw new IllegalArgumentException("Foreign addition " + full);
            var recipe = withId(p, full);
            put(recipe.id(), new Edit(Action.ADD, recipe));
        }

        public void replace(Process p) {
            var recipe = withId(p, p.id());
            put(recipe.id(), new Edit(Action.REPLACE, recipe));
        }

        public void disable(String id) {
            put(key(id), new Edit(Action.DISABLE, null));
        }
    }

    /** Publication and lookup use one snapshot, including the machine-specific sorted lists. */
    private record Snapshot(
            Map<String, Process> byId,
            List<Process> rows,
            Map<String, List<Process>> machines,
            Gameplay.State state) {
        static Snapshot of(List<Process> rows) {
            ProcessWire.validate(rows);
            var names = new LinkedHashMap<String, Process>();
            var sorted = new HashMap<String, List<Process>>();
            for (var recipe : rows) {
                if (names.putIfAbsent(recipe.id(), recipe) != null)
                    throw new IllegalArgumentException("Duplicate recipe " + recipe.id());
                sorted.computeIfAbsent(recipe.machine(), ignored -> new ArrayList<>()).add(recipe);
            }
            var specificity =
                    Comparator.comparingInt(
                                    (Process p) ->
                                            p.itemsIn().size()
                                                    + p.fluidsIn().size()
                                                    + (p.catalyst().isEmpty() ? 0 : 1))
                            .reversed();
            sorted.replaceAll((k, v) -> v.stream().sorted(specificity).toList());
            return new Snapshot(
                    Map.copyOf(names), List.copyOf(rows), Map.copyOf(sorted), Gameplay.current());
        }
    }

    private static final class Registry {
        private static final Map<String, Map<String, Edit>> addons = new TreeMap<>();
        private static Map<String, Process> overrides = Map.of();
        private static Set<String> removed = Set.of();
        private static Consumer<Process> validateContent = ignored -> {};
        private static Runnable notifyClients = () -> {};
        private static boolean ecology = true;
        private static Map<String, Map<String, Map<String, String>>> providers = Map.of();
        private static Map<String, Map<String, String>> pack = Map.of();
        private static Consumer<Gameplay.State> checkRules = ignored -> {};
        private static volatile Snapshot local =
                build(
                        addons,
                        overrides,
                        removed,
                        validateContent,
                        ecology,
                        Gameplay.decode(pack),
                        checkRules);
        private static volatile Snapshot remote;

        static Snapshot view() {
            var network = remote;
            return network == null ? local : network;
        }

        static Snapshot build(
                Map<String, Map<String, Edit>> layers,
                Map<String, Process> overrides,
                Set<String> removed,
                Consumer<Process> check,
                boolean eco,
                Gameplay.State state,
                Consumer<Gameplay.State> ruleCheck) {
            return Gameplay.checking(
                    state,
                    () -> {
                        ruleCheck.accept(state);
                        return assemble(layers, overrides, removed, check, eco);
                    });
        }

        private static Snapshot assemble(
                Map<String, Map<String, Edit>> layers,
                Map<String, Process> overrides,
                Set<String> removed,
                Consumer<Process> check,
                boolean eco) {
            var all = new LinkedHashMap<String, Process>();
            for (var p : Catalog.builtins()) all.put(p.id(), p);
            // Resolve additions before replacements so two providers never depend on iteration
            // order.
            var patches = new TreeMap<String, Edit>();
            for (var layer : layers.values()) {
                for (var e : new TreeMap<>(layer).entrySet()) {
                    String id = e.getKey();
                    var edit = e.getValue();
                    if (edit.action() == Action.ADD) {
                        if (all.putIfAbsent(id, edit.recipe()) != null)
                            throw new IllegalArgumentException("Existing process " + id);
                    } else if (patches.putIfAbsent(id, edit) != null)
                        throw new IllegalArgumentException("Conflicting providers for " + id);
                }
            }
            patches.forEach(
                    (id, edit) -> {
                        if (!all.containsKey(id))
                            throw new IllegalArgumentException("Unknown default " + id);
                        if (edit.action() == Action.DISABLE) all.remove(id);
                        else all.put(id, edit.recipe());
                    });
            all.putAll(new TreeMap<>(overrides));
            removed.forEach(all::remove);
            var effective =
                    LegacyMaterials.adapt(
                            all.values().stream().filter(p -> eco || !p.eco()).toList());
            effective.forEach(
                    recipe -> {
                        validate(recipe);
                        check.accept(recipe);
                    });
            return Snapshot.of(effective);
        }

        static Gameplay.State resolve(
                Map<String, Map<String, Map<String, String>>> layers,
                Map<String, Map<String, String>> pack) {
            var defaults = new TreeMap<String, Map<String, String>>();
            for (var owner : layers.values())
                owner.forEach(
                        (key, row) -> {
                            if (defaults.putIfAbsent(key, row) != null)
                                throw new IllegalArgumentException(
                                        "Conflicting gameplay providers for " + key);
                        });
            defaults.putAll(pack);
            return Gameplay.decode(defaults);
        }

        static boolean changed(Snapshot a, Snapshot b) {
            return !a.rows().equals(b.rows())
                    || !a.state().definitions().equals(b.state().definitions());
        }

        static synchronized void install(
                String owner, Map<String, Edit> actions, Map<String, Map<String, String>> edits) {
            var next = new TreeMap<>(addons);
            var updated = new TreeMap<>(providers);
            if (actions != null) {
                if (actions.isEmpty()) next.remove(owner);
                else next.put(owner, actions);
            }
            if (edits != null) {
                if (edits.isEmpty()) updated.remove(owner);
                else updated.put(owner, edits);
            }
            // Providers live across worlds. A server override must never mask an invalid
            // provider that would prevent unloading the pack or closing the next world.
            if (!pack.isEmpty() || !overrides.isEmpty() || !removed.isEmpty())
                build(
                        next,
                        Map.of(),
                        Set.of(),
                        validateContent,
                        ecology,
                        resolve(updated, Map.of()),
                        checkRules);
            var state = resolve(updated, pack);
            var result =
                    build(next, overrides, removed, validateContent, ecology, state, checkRules);
            addons.clear();
            addons.putAll(next);
            providers = Map.copyOf(updated);
            if (changed(result, local)) {
                local = result;
                notifyClients.run();
            }
        }
    }

    /**
     * All active processes. The returned list is immutable and may be retained for a single pass.
     */
    public static List<Process> processes() {
        return Registry.view().rows();
    }

    /** Resolves a qualified ID or a historical built-in save ID. */
    public static Process process(String id) {
        if (id == null || id.isEmpty()) return null;
        return Registry.view()
                .byId()
                .get(
                        id.startsWith("chera:") && LOCAL.matcher(id.substring(6)).matches()
                                ? id.substring(6)
                                : id);
    }

    /** Internal lifecycle hook. Revalidates host mappings without discarding addon registration. */
    public static void refresh() {
        synchronized (Registry.class) {
            Registry.local =
                    Registry.build(
                            Registry.addons,
                            Registry.overrides,
                            Registry.removed,
                            Registry.validateContent,
                            Registry.ecology,
                            Registry.local.state(),
                            Registry.checkRules);
        }
    }

    /** Installs an entire server pack after parsing and item/fluid validation. */
    public static void applyDatapack(
            List<Process> entries,
            Set<String> disabled,
            Consumer<Process> check,
            boolean ecology,
            Runnable notifyClients) {
        applyDatapack(entries, disabled, check, ecology, notifyClients, Map.of(), ignored -> {});
    }

    /**
     * Atomically installs the server's rules and processes after validating the entire candidate.
     */
    public static void applyDatapack(
            List<Process> entries,
            Set<String> disabled,
            Consumer<Process> check,
            boolean ecology,
            Runnable notifyClients,
            Map<String, Map<String, String>> definitions,
            Consumer<Gameplay.State> ruleCheck) {
        var replacements = new TreeMap<String, Process>();
        var blocked = new HashSet<String>();
        for (String id : disabled) blocked.add(key(id));
        for (var p : entries) {
            var row = withId(p, p.id());
            if (blocked.contains(row.id()) || replacements.putIfAbsent(row.id(), row) != null)
                throw new IllegalArgumentException("Duplicate data pack entry " + row.id());
        }
        synchronized (Registry.class) {
            var pack = new TreeMap<String, Map<String, String>>();
            definitions.forEach((k, v) -> pack.put(k, Map.copyOf(v)));
            var state = Registry.resolve(Registry.providers, pack);
            var next =
                    Registry.build(
                            Registry.addons,
                            replacements,
                            blocked,
                            check,
                            ecology,
                            state,
                            ruleCheck);
            Registry.pack = Map.copyOf(pack);
            Registry.checkRules = ruleCheck;
            Registry.overrides = Map.copyOf(replacements);
            Registry.removed = Set.copyOf(blocked);
            Registry.validateContent = check;
            Registry.notifyClients = notifyClients;
            Registry.ecology = ecology;
            if (Registry.changed(next, Registry.local)) Registry.local = next;
        }
    }

    /** Releases this world's resources without deleting startup providers. */
    public static void clearDatapack() {
        applyDatapack(List.of(), Set.of(), ignored -> {}, true, () -> {});
    }

    /** Publishes a complete projection on a remote client, or clears it on disconnect. */
    public static void remote(List<Process> entries) {
        remote(entries, Gameplay.decode(Map.of()));
    }

    /** Swaps the client view only after its accompanying machine and catalyst definitions pass. */
    public static void remote(List<Process> entries, Gameplay.State state) {
        Registry.remote =
                entries == null ? null : Gameplay.checking(state, () -> Snapshot.of(entries));
    }
}
