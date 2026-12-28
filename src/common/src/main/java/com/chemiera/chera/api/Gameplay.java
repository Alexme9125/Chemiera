package com.chemiera.chera.api;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Loader-independent rules for the current server, or its complete projection on a client. */
public final class Gameplay {
    /** Resource folders under data/namespace/chera. */
    public static final List<String> FOLDERS =
            List.of("machines", "vehicles", "recovery", "catalysts");

    /** Total number of overrides, across all owners and world packs. */
    public static final int MAX_RULES = 512;

    private static final ThreadLocal<State> CANDIDATE = new ThreadLocal<>();

    private Gameplay() {}

    /** Immutable indexes and the effective changes relative to the bundled rules. */
    public static final class State {
        private final Map<String, MachineRule> machines;
        private final Map<String, VehicleRule> vehicles;
        private final Map<String, RecoveryRule> recovery;
        private final Map<String, CatalystRule> catalysts;
        private final Set<String> spentItems;
        private final Map<String, Map<String, String>> definitions;

        private State(Map<String, Map<String, String>> data) {
            if (data.size() > MAX_RULES)
                throw new IllegalArgumentException("Too many gameplay rules");
            Map<String, Map<String, String>> edits = new TreeMap<>();
            data.forEach(
                    (path, fields) -> {
                        int slash = path.indexOf('/');
                        if (slash <= 0 || !FOLDERS.contains(path.substring(0, slash)))
                            throw new IllegalArgumentException("Unknown rule " + path);
                        RuleFields.resource(path.substring(slash + 1));
                        if (fields.size() > 48)
                            throw new IllegalArgumentException("Too many fields " + path);
                        for (var entry : fields.entrySet()) {
                            if (!entry.getKey().matches("[a-z][a-z0-9_]{0,47}")
                                    || entry.getValue().length() > 512)
                                throw new IllegalArgumentException("Invalid field in " + path);
                        }
                        edits.put(path, Map.copyOf(fields));
                    });
            definitions = Collections.unmodifiableMap(edits);
            machines = read("machines", MachineRule.defaults(), MachineRule::parse);
            vehicles = read("vehicles", VehicleRule.defaults(), VehicleRule::parse);
            recovery = read("recovery", RecoveryRule.defaults(), RecoveryRule::parse);
            catalysts = read("catalysts", CatalystRule.defaults(), CatalystRule::parse);
            var spent = new HashSet<String>();
            for (var rule : catalysts.values()) {
                if (catalysts.containsKey(rule.spent()) || !spent.add(rule.spent()))
                    throw new IllegalArgumentException("Ambiguous spent catalyst " + rule.spent());
            }
            spentItems = Set.copyOf(spent);
        }

        private <T> Map<String, T> read(
                String folder,
                Map<String, Map<String, String>> original,
                java.util.function.BiFunction<String, RuleFields, T> parser) {
            var rows = new TreeMap<>(original);
            definitions.forEach(
                    (key, row) -> {
                        if (!key.startsWith(folder + "/")) return;
                        String id = key.substring(folder.length() + 1);
                        if (row.equals(Map.of("disabled", "true"))) rows.remove(id);
                        else rows.put(id, row);
                    });
            var map = new LinkedHashMap<String, T>();
            rows.forEach(
                    (id, row) -> {
                        try {
                            RuleFields fields = new RuleFields(row);
                            map.put(id, parser.apply(id, fields));
                            fields.finish();
                        } catch (RuntimeException e) {
                            throw new IllegalArgumentException(
                                    "Invalid " + folder + "/" + id + " (" + e.getMessage() + ")",
                                    e);
                        }
                    });
            return Collections.unmodifiableMap(map);
        }

        /** Controller profiles keyed by full identifier. */
        public Map<String, MachineRule> machines() {
            return machines;
        }

        /** Vehicle parameters keyed by registered vehicle type. */
        public Map<String, VehicleRule> vehicles() {
            return vehicles;
        }

        /** Finite recovery methods keyed by persistent, namespaced ID. */
        public Map<String, RecoveryRule> recovery() {
            return recovery;
        }

        /** Active catalysts with wear rules. Omitted items are permanent. */
        public Map<String, CatalystRule> catalysts() {
            return catalysts;
        }

        /** Items automation may remove from a catalyst slot. */
        public Set<String> spentItems() {
            return spentItems;
        }

        /** Flat definitions for synchronizing this exact state, including deletions. */
        public Map<String, Map<String, String>> definitions() {
            return definitions;
        }
    }

    private static final class Holder {
        static final State BASE = new State(Map.of());
    }

    /** Parses an isolated snapshot, without publishing it. */
    public static State decode(Map<String, Map<String, String>> data) {
        return data.isEmpty() ? Holder.BASE : new State(data);
    }

    /** Query on demand. References returned by a previous call remain immutable after reload. */
    public static State current() {
        State state = CANDIDATE.get();
        return state == null ? ChemieraApi.gameplay() : state;
    }

    /** Validates a dependent object against a candidate state without global partial changes. */
    public static <T> T checking(State state, Supplier<T> action) {
        State before = CANDIDATE.get();
        try {
            CANDIDATE.set(Objects.requireNonNull(state));
            return action.get();
        } finally {
            if (before == null) CANDIDATE.remove();
            else CANDIDATE.set(before);
        }
    }

    /** All edits from one provider. Unknown fields, duplicate keys or conflicting owners fail. */
    public interface Registrar {
        /** Defines a complete rule. Use a qualified ID when editing another namespace. */
        void set(String folder, String id, Map<String, ?> fields);

        /** Hides a rule until the provider withdraws that edit. */
        void disable(String folder, String id);
    }

    /** Replace only this owner's rules, retaining its existing process defaults. */
    public static void configure(String owner, Consumer<Registrar> action) {
        ChemieraApi.installRules(owner, (r, unused) -> action.accept(r), false);
    }

    /** Replace this owner's rules and processes together, for example a machine and its recipes. */
    public static void configure(
            String owner, BiConsumer<Registrar, ChemieraApi.Registrar> action) {
        ChemieraApi.installRules(owner, action, true);
    }

    static final class Builder implements Registrar {
        final Map<String, Map<String, String>> edits = new TreeMap<>();
        final String owner;

        Builder(String owner) {
            this.owner = owner;
        }

        @Override
        public void set(String folder, String id, Map<String, ?> fields) {
            String key =
                    folder + "/" + RuleFields.resource(id.contains(":") ? id : owner + ":" + id);
            if (!FOLDERS.contains(folder))
                throw new IllegalArgumentException("Unknown rule category " + folder);
            Map<String, String> row = new TreeMap<>();
            fields.forEach(
                    (k, v) -> {
                        if (!(v instanceof String || v instanceof Number || v instanceof Boolean))
                            throw new IllegalArgumentException("Invalid rule field " + k);
                        row.put(k, v.toString());
                    });
            if (edits.putIfAbsent(key, Map.copyOf(row)) != null)
                throw new IllegalArgumentException("Duplicate rule " + key);
        }

        @Override
        public void disable(String folder, String id) {
            set(folder, id, Map.of("disabled", true));
        }
    }
}
