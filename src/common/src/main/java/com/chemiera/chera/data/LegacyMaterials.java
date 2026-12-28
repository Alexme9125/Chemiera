package com.chemiera.chera.data;

import com.chemiera.chera.data.Catalog.Entry;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Names retained in every build so a later Machinera upgrade never removes a saved block, stack,
 * sealed bucket or cell. Only the input comparison and the recipe's product change.
 */
public final class LegacyMaterials {
    private static final String NATIVE = "mhera:";
    private static final String COMPAT = "chera:legacy_";
    private static final Map<String, Entry> MATERIALS = read();
    private static volatile Map<String, String> aliases = names(Set.of());

    private LegacyMaterials() {}

    private static Map<String, Entry> read() {
        var all = new LinkedHashMap<String, Entry>();
        try (var in =
                new BufferedReader(
                        new InputStreamReader(
                                Objects.requireNonNull(
                                        LegacyMaterials.class.getResourceAsStream(
                                                "/chera/legacy.tsv")),
                                StandardCharsets.UTF_8))) {
            in.readLine();
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] row = line.split("\t", -1);
                if (row.length != 4
                        || !row[0].matches("[a-z0-9_]+")
                        || !Set.of("fluid", "item").contains(row[1])
                        || all.putIfAbsent(
                                        row[0],
                                        new Entry(
                                                "legacy_" + row[0],
                                                row[1],
                                                row[2] + "（兼容）",
                                                row[3] + " (Legacy)"))
                                != null)
                    throw new IllegalStateException("Invalid Chemiera compatibility entry " + line);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(all);
    }

    /** All supported logical material paths, in stable registration order. */
    public static Map<String, Entry> materials() {
        return MATERIALS;
    }

    /** Appends retained items to both modern and historical registries before world loading. */
    public static void register(Map<String, Entry> entries) {
        for (var e : MATERIALS.values()) {
            var previous = entries.putIfAbsent(e.id(), e);
            if (previous != null && !e.equals(previous))
                throw new IllegalStateException("Chemiera compatibility ID conflict " + e.id());
        }
    }

    private static Map<String, String> names(Set<String> missing) {
        var result = new LinkedHashMap<String, String>();
        for (String key : MATERIALS.keySet()) {
            String main = NATIVE + key, retained = COMPAT + key;
            if (missing.contains(key)) result.put(main, retained);
            else result.put(retained, main);
        }
        return Map.copyOf(result);
    }

    /** Selects missing native paths by capability. A version string alone is not sufficient. */
    public static synchronized boolean select(Set<String> missing) {
        if (!MATERIALS.keySet().containsAll(missing))
            throw new IllegalArgumentException("Unknown Chemiera compatibility entries " + missing);
        var next = names(missing);
        if (next.equals(aliases)) return false;
        aliases = next;
        return true;
    }

    /** Maps a material to the single active product ID. All unrelated names are preserved. */
    public static String canonical(String id) {
        return id == null ? null : aliases.getOrDefault(id, id);
    }

    /** Retained source, bucket and cell entries on a host that already supplies this material. */
    public static boolean hidden(String path) {
        if (!path.startsWith("legacy_")) return false;
        String source = path.replaceFirst("_(cell|bucket)$", "");
        String id = "chera:" + source;
        return !id.equals(canonical(id));
    }

    private static List<Part> lane(List<Part> parts) {
        return parts.stream()
                .map(
                        p -> {
                            var name = canonical(p.id());
                            if (name.equals(p.id())) return p;
                            return new Part(
                                    name, p.amount(), p.chance(), p.bonus(), p.bonusChance());
                        })
                .toList();
    }

    /**
     * Keeps recipe ordering, tuning, chance lanes and display text identical on both host lines.
     */
    public static synchronized List<Process> adapt(List<Process> source) {
        return source.stream()
                .map(
                        row ->
                                new Process(
                                        row.id(),
                                        row.machine(),
                                        lane(row.itemsIn()),
                                        lane(row.fluidsIn()),
                                        lane(row.itemsOut()),
                                        lane(row.fluidsOut()),
                                        canonical(row.catalyst()),
                                        row.ticks(),
                                        row.fe(),
                                        row.heat(),
                                        row.pressure(),
                                        row.group(),
                                        row.equation(),
                                        row.note(),
                                        row.eco()))
                .toList();
    }
}
