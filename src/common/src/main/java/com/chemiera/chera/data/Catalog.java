package com.chemiera.chera.data;

import com.chemiera.chera.api.ChemieraApi;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/** Immutable catalog used by registration, machine simulation, and recipe viewers. */
public final class Catalog {
    /** Local registry path, content family and localized names. */
    public record Entry(String id, String kind, String zh, String en) {}

    /** Atlas paths and the opaque tint shared with the bucket and cell artwork. */
    public record FluidArt(String still, String flowing, int tint) {}

    /**
     * A single lane. A chance-only yield can be zero. A bonus is a separately rolled increment on a
     * guaranteed stack, never a second lane with the same item.
     */
    public record Part(String id, int amount, int chance, int bonus, int bonusChance) {
        /** Fixed or chance-only output, compatible with the original three-field tables. */
        public Part(String id, int amount, int chance) {
            this(id, amount, chance, 0, 0);
        }

        public Part {
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || amount <= 0
                    || chance <= 0
                    || chance > 10000
                    || bonus < 0
                    || (bonus == 0) != (bonusChance == 0)
                    || bonusChance < 0
                    || bonusChance > 10000
                    || (bonus > 0 && (chance != 10000 || (long) amount + bonus > 64)))
                throw new IllegalArgumentException(
                        id + " / " + amount + " / " + chance + " / " + bonus + " / " + bonusChance);
        }

        /** The least a completed batch can deliver. */
        public int guaranteedAmount() {
            return chance < 10000 ? 0 : amount + (bonusChance == 10000 ? bonus : 0);
        }

        /** Capacity to reserve before spending any FE. */
        public int maximumAmount() {
            return amount + bonus;
        }

        /** True for either a chance-only yield or a guaranteed yield with an optional extra. */
        public boolean variable() {
            return guaranteedAmount() != maximumAmount();
        }

        /** Locale-neutral suffix for the batch preview. The stack itself shows its base count. */
        public String oddsLabel() {
            if (chance == 10000 && bonus == 0) return "";
            int rate = bonus > 0 ? bonusChance : chance;
            String percent = BigDecimal.valueOf(rate, 2).stripTrailingZeros().toPlainString() + "%";
            return bonus > 0 ? "+" + bonus + " (" + percent + ")" : percent;
        }
    }

    /** One complete batch, including independent lanes, catalyst and player-facing theory. */
    public record Process(
            String id,
            String machine,
            List<Part> itemsIn,
            List<Part> fluidsIn,
            List<Part> itemsOut,
            List<Part> fluidsOut,
            String catalyst,
            int ticks,
            int fe,
            int heat,
            int pressure,
            String group,
            String equation,
            String note,
            boolean eco) {
        /**
         * The deep block can feed a normal ore lane, unless the recipe explicitly calls for both
         * variants. Never count a stack towards two requirements.
         */
        public String alternative(Part input) {
            String deep = DEEP_ORES.get(input.id());
            if (deep != null) {
                for (Part other : itemsIn) if (deep.equals(other.id())) return null;
            }
            return deep;
        }

        /** Matches an actual stack ID to a single item input, leaving outputs unchanged. */
        public boolean accepts(Part input, String stack) {
            return input.id().equals(stack) || stack.equals(alternative(input));
        }

        public Process {
            itemsIn = checked(itemsIn, 64, false);
            fluidsIn = checked(fluidsIn, 8000, false);
            itemsOut = checked(itemsOut, 64, true);
            fluidsOut = checked(fluidsOut, 8000, false);
            if (ticks <= 0
                    || fe < 0
                    || heat < 0
                    || heat > 3
                    || pressure < 0
                    || pressure > 3
                    || itemsIn.isEmpty() && fluidsIn.isEmpty()
                    || itemsOut.isEmpty() && fluidsOut.isEmpty())
                throw new IllegalArgumentException(id);
        }
    }

    /**
     * Stable batch identity. Changing translations or the handbook category is presentation-only.
     */
    public static long executionKey(Process recipe) {
        String definition =
                recipe.id()
                        + "|"
                        + recipe.machine()
                        + "|"
                        + recipe.itemsIn()
                        + "|"
                        + recipe.fluidsIn()
                        + "|"
                        + recipe.itemsOut()
                        + "|"
                        + recipe.fluidsOut()
                        + "|"
                        + recipe.catalyst()
                        + "|"
                        + recipe.ticks()
                        + "|"
                        + recipe.fe()
                        + "|"
                        + recipe.heat()
                        + "|"
                        + recipe.pressure();
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < definition.length(); i++)
            hash = (hash ^ definition.charAt(i)) * 0x100000001b3L;
        return hash == 0 ? 1 : hash;
    }

    /** True for registered geological blocks, including both hosts of each ore. */
    public static boolean isOre(String path) {
        Entry entry = entry(path);
        return entry != null && entry.kind().equals("ore");
    }

    private static Map<String, String> deepOres() {
        var pairs = new HashMap<String, String>();
        for (Entry entry : ALL) {
            if (entry.id().startsWith("deepslate_") && isOre(entry.id())) {
                String base = entry.id().substring("deepslate_".length());
                if (!isOre(base)) throw new IllegalStateException(entry.id());
                pairs.put("chera:" + base, "chera:" + entry.id());
            }
        }
        return Map.copyOf(pairs);
    }

    /** Original definition for comparing pre-extension saves, before server overrides. */
    public static Process builtin(String id) {
        return id == null ? null : ORIGINAL.get(id);
    }

    private static List<Part> checked(List<Part> parts, int capacity, boolean itemOutput) {
        Set<String> ids = new HashSet<>();
        for (Part p : parts) {
            if (!ids.add(p.id())
                    || p.maximumAmount() > capacity
                    || (!itemOutput && (p.chance() != 10000 || p.bonus() != 0))) {
                throw new IllegalArgumentException("Invalid process lane " + p);
            }
        }
        return List.copyOf(parts);
    }

    private Catalog() {}

    private static final Map<String, Process> ORIGINAL =
            load(
                    "processes",
                    r ->
                            new Process(
                                    r[0],
                                    r[1],
                                    parts(r[2]),
                                    parts(r[3]),
                                    parts(r[4]),
                                    parts(r[5]),
                                    r[6],
                                    num(r[7]),
                                    num(r[8]),
                                    num(r[9]),
                                    num(r[10]),
                                    r[11],
                                    r[12],
                                    r[13],
                                    r[14].equals("1")));

    private static final Map<String, Entry> ENTRIES = loadEntries();
    private static final List<Entry> ALL = List.copyOf(ENTRIES.values());
    private static final Map<String, String> DEEP_ORES = deepOres();
    private static final Map<String, FluidArt> FLUID_ART =
            load(
                    "fluid-art",
                    r ->
                            new FluidArt(
                                    "block/" + r[1] + "_still",
                                    "block/" + r[1] + "_flow",
                                    0xff000000 | Integer.parseInt(r[2], 16)));

    /** Appearance of a registered fluid, including retained compatibility IDs. */
    public static FluidArt fluidArt(String id) {
        return Objects.requireNonNull(FLUID_ART.get(id), id);
    }

    /** Unmodified bundled rows in declaration order. */
    public static List<Process> builtins() {
        return List.copyOf(ORIGINAL.values());
    }

    /** Rebind process ingredients after checking native registry capabilities. */
    public static void refresh() {
        ChemieraApi.refresh();
    }

    /** Called by the client transport after the final validated fragment. */
    public static void useRemote(List<Process> rows) {
        ChemieraApi.remote(Objects.requireNonNull(rows));
    }

    /** Clear the remote projection when the connection ends. */
    public static void clearRemote() {
        ChemieraApi.remote(null);
    }

    private static int num(String s) {
        return Integer.parseInt(s);
    }

    private static Map<String, Entry> loadEntries() {
        Map<String, Entry> entries = load("entries", r -> new Entry(r[0], r[1], r[2], r[3]));
        for (Entry e : List.copyOf(entries.values()))
            if (e.kind.equals("catalyst") && e.id.startsWith("advanced_")) {
                String id = "spent_" + e.id;
                if (entries.putIfAbsent(id, new Entry(id, "spent", "失活的" + e.zh, "Spent " + e.en))
                        != null) throw new IllegalStateException(id);
            }
        LegacyMaterials.register(entries);
        return entries;
    }

    private static List<Part> parts(String line) {
        if (line.isBlank()) return List.of();
        List<Part> parts = new ArrayList<>();
        for (String term : line.split(",")) {
            String[] tokens = term.split("@", -1);
            if (tokens.length != 2 && tokens.length != 3 && tokens.length != 5)
                throw new IllegalArgumentException("Bad process quantity " + term);
            parts.add(
                    new Part(
                            tokens[0],
                            num(tokens[1]),
                            tokens.length >= 3 ? num(tokens[2]) : 10000,
                            tokens.length == 5 ? num(tokens[3]) : 0,
                            tokens.length == 5 ? num(tokens[4]) : 0));
        }
        return List.copyOf(parts);
    }

    private static <T> Map<String, T> load(String path, Function<String[], T> parse) {
        Map<String, T> map = new LinkedHashMap<>();
        try (var in =
                new BufferedReader(
                        new InputStreamReader(
                                Objects.requireNonNull(
                                        Catalog.class.getResourceAsStream(
                                                "/chera/" + path + ".tsv"),
                                        path),
                                StandardCharsets.UTF_8))) {
            String s;
            int n = 1;
            in.readLine();
            while ((s = in.readLine()) != null) {
                n++;
                if (s.isBlank() || s.startsWith("#")) continue;
                String[] r = s.split("\t", -1);
                try {
                    if (!r[0].matches("[a-z0-9_]+")
                            || map.putIfAbsent(r[0], parse.apply(r)) != null)
                        throw new IllegalArgumentException(r[0]);
                } catch (RuntimeException e) {
                    throw new IllegalStateException(path + " line " + n + ": " + s, e);
                }
            }
            return map;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** All registered content paths, including spent catalysts. */
    public static List<Entry> entries() {
        return ALL;
    }

    /** All active batches in this world, including installed optional routes. */
    public static List<Process> processes() {
        return ChemieraApi.processes();
    }

    /** Returns the process by local id, or null if the recipe was removed. */
    public static Process process(String id) {
        return ChemieraApi.process(id);
    }

    /** Looks up a local item or fluid by bare registry path. */
    public static Entry entry(String id) {
        return id == null ? null : ENTRIES.get(id);
    }
}
