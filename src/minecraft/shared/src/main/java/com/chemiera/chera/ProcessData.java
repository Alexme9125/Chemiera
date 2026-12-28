package com.chemiera.chera;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.MachineLayout;
import com.chemiera.chera.sync.ProcessSync;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.LoggerFactory;

/** The winning server resource for each namespaced ID defines exactly one process or deletion. */
public final class ProcessData {
    private static volatile GameplayData.Pack pending;
    private static volatile boolean started;
    private static final int MAX_VARIANTS = 512;
    private static final Set<String> FIELDS =
            Set.of(
                    "machine",
                    "items_in",
                    "items_out",
                    "fluids_in",
                    "fluids_out",
                    "catalyst",
                    "ticks",
                    "fe_per_tick",
                    "heat",
                    "pressure",
                    "group",
                    "equation",
                    "note",
                    "disabled");
    private static final Set<String> SIMPLE = Set.of("id", "tag", "amount");
    private static final Set<String> YIELD =
            Set.of("id", "amount", "chance", "bonus", "bonus_chance");

    private ProcessData() {}

    // Tags are rebound after the resource listener. Reading the registry in that listener
    // would make a newly installed pack see the last world's tag membership.
    static void prepare(ResourceManager manager) {
        pending = GameplayData.read(manager);
    }

    static void start(ResourceManager manager) {
        var pack = GameplayData.read(manager);
        pending = null;
        publish(pack);
        started = true;
    }

    static void tagsReady() {
        if (!started) return;
        var pack = pending;
        pending = null;
        if (pack != null) publish(pack);
    }

    static void stop() {
        started = false;
        pending = null;
        trayCache = null;
        ChemieraApi.clearDatapack();
    }

    private static void publish(GameplayData.Pack pack) {
        var changed = new ArrayList<Process>();
        var disabled = new HashSet<String>();
        for (var source : pack.recipes()) {
            try {
                parse(source.id(), source.json(), changed, disabled);
            } catch (RuntimeException failure) {
                throw new IllegalArgumentException(
                        "Invalid Chemiera process "
                                + source.location()
                                + " ("
                                + failure.getMessage()
                                + ")",
                        failure);
            }
        }
        ChemieraApi.applyDatapack(
                changed,
                disabled,
                ProcessData::validateMaterials,
                Chemiera.eco(),
                ProcessSync::broadcast,
                pack.rules(),
                GameplayData::validate);
        LoggerFactory.getLogger("Chemiera")
                .info(
                        "Process catalog: {} active, {} data definitions, {} disabled, {} gameplay rules",
                        ChemieraApi.processes().size(),
                        changed.size(),
                        disabled.size(),
                        pack.rules().size());
    }

    private static void parse(
            String name, JsonObject json, List<Process> changed, Set<String> disabled) {
        String id = ChemieraApi.key(name);
        fields(json, FIELDS);
        if (json.has("disabled")) {
            disabled.add(id);
            return;
        }
        var solids = choices(json, "items_in");
        var liquids = choices(json, "fluids_in");
        long variants = (long) solids.size() * liquids.size();
        if (variants > MAX_VARIANTS || changed.size() + variants > 2048)
            throw new IllegalArgumentException("Too many tag combinations for " + id);
        var itemsOut = parts(json, "items_out");
        var fluidsOut = parts(json, "fluids_out");
        int count = 0;
        for (var items : solids)
            for (var fluids : liquids) {
                String key = id;
                if (count++ > 0) {
                    String input = items.toString() + "|" + fluids;
                    key =
                            name
                                    + "/tag_"
                                    + UUID.nameUUIDFromBytes(
                                            input.getBytes(StandardCharsets.UTF_8));
                }
                changed.add(
                        new Process(
                                key,
                                text(json, "machine", null),
                                items,
                                fluids,
                                itemsOut,
                                fluidsOut,
                                text(json, "catalyst", ""),
                                number(json, "ticks", null),
                                number(json, "fe_per_tick", null),
                                number(json, "heat", 0),
                                number(json, "pressure", 0),
                                text(json, "group", "inorganic"),
                                text(json, "equation", ""),
                                text(json, "note", ""),
                                false));
            }
    }

    private static List<List<Part>> choices(JsonObject json, String field) {
        List<List<Part>> branches = List.of(List.of());
        if (!json.has(field)) return branches;
        boolean fluid = field.equals("fluids_in");
        var array = json.getAsJsonArray(field);
        if (array.size() > (fluid ? 4 : 6)) throw new IllegalArgumentException("Too many inputs");
        for (var element : array) {
            var lane = element.getAsJsonObject();
            fields(lane, SIMPLE);
            if (lane.has("tag") == lane.has("id"))
                throw new IllegalArgumentException("Input needs one id or tag");
            String value = lane.has("tag") ? "#" + text(lane, "tag", null) : text(lane, "id", null);
            List<String> names =
                    !value.startsWith("#")
                            ? List.of(value)
                            : fluid
                                    ? MaterialTags.fluids(value.substring(1))
                                    : MaterialTags.items(value.substring(1));
            if (value.startsWith("#")) {
                names =
                        names.stream()
                                .map(
                                        id -> {
                                            if (!fluid) return id;
                                            var medium = Chemiera.fluid(id);
                                            return medium
                                                            instanceof
                                                            net.minecraft.world.level.material
                                                                            .FlowingFluid
                                                                    flow
                                                    ? Chemiera.fluidId(flow.getSource())
                                                    : id;
                                        })
                                .map(com.chemiera.chera.data.LegacyMaterials::canonical)
                                .distinct()
                                .sorted()
                                .toList();
            }
            if (names.isEmpty()) throw new IllegalArgumentException("Empty input tag " + value);
            if ((long) names.size() * branches.size() > MAX_VARIANTS)
                throw new IllegalArgumentException("Too many choices for " + value);
            int amount = number(lane, "amount", null);
            List<List<Part>> next = new ArrayList<>();
            for (var branch : branches)
                for (var item : names) {
                    if (branch.stream().anyMatch(p -> p.id().equals(item))) continue;
                    var row = new ArrayList<>(branch);
                    row.add(new Part(item, amount, 10000));
                    next.add(List.copyOf(row));
                }
            if (next.isEmpty()) throw new IllegalArgumentException("Duplicate input " + value);
            branches = next;
        }
        return branches;
    }

    private static List<Part> parts(JsonObject json, String field) {
        if (!json.has(field)) return List.of();
        var list = new ArrayList<Part>();
        for (JsonElement item : json.getAsJsonArray(field)) {
            var part = item.getAsJsonObject();
            fields(part, field.equals("items_out") ? YIELD : Set.of("id", "amount"));
            list.add(
                    new Part(
                            text(part, "id", null),
                            number(part, "amount", null),
                            number(part, "chance", 10000),
                            number(part, "bonus", 0),
                            number(part, "bonus_chance", 0)));
        }
        return List.copyOf(list);
    }

    private static void fields(JsonObject json, Set<String> allowed) {
        for (String key : json.keySet())
            if (!allowed.contains(key)) throw new IllegalArgumentException("Unknown field " + key);
    }

    private static String text(JsonObject obj, String key, String fallback) {
        if (!obj.has(key) && fallback != null) return fallback;
        if (!obj.has(key)
                || !obj.get(key).isJsonPrimitive()
                || !obj.getAsJsonPrimitive(key).isString())
            throw new IllegalArgumentException(key + " must be a string");
        return obj.get(key).getAsString();
    }

    private static int number(JsonObject obj, String key, Integer fallback) {
        if (!obj.has(key) && fallback != null) return fallback;
        if (!obj.has(key)
                || !obj.get(key).isJsonPrimitive()
                || !obj.getAsJsonPrimitive(key).isNumber()
                || !obj.get(key).getAsString().matches("[0-9]{1,9}"))
            throw new IllegalArgumentException(key + " must be a nonnegative integer");
        return obj.get(key).getAsInt();
    }

    private static int itemSlots(String id, List<Part> parts, int slots) {
        int required = 0;
        for (var part : parts) {
            var stack = Chemiera.stack(part.id(), 1);
            if (stack.isEmpty())
                throw new IllegalArgumentException(id + " missing item " + part.id());
            int maximum = Math.min(stack.getMaxStackSize(), 64);
            required += 1 + (part.maximumAmount() - 1) / maximum;
        }
        if (required > slots)
            throw new IllegalArgumentException(
                    id + " requires " + required + " item slots, limit " + slots);
        return required;
    }

    private record Trays(List<Process> source, Set<Process> expanded) {}

    private static volatile Trays trayCache;

    /** True if a pool requires the item tray upgrade, including low-stack-size reagents. */
    public static boolean needsTray(Process process) {
        if (!MachineLayout.of(process.machine()).expandable()) return false;
        var snapshot = ChemieraApi.processes();
        var cache = trayCache;
        if (cache == null || cache.source() != snapshot) {
            Set<Process> expanded = Collections.newSetFromMap(new IdentityHashMap<>());
            for (var p : snapshot) {
                if (MachineLayout.of(p.machine()).expandable()
                        && (!p.eco() || Chemiera.eco())
                        && (itemSlots(p.id(), p.itemsIn(), 6) > 4
                                || itemSlots(p.id(), p.itemsOut(), 6) > 4)) expanded.add(p);
            }
            cache = new Trays(snapshot, expanded);
            trayCache = cache;
        }
        return cache.expanded().contains(process);
    }

    private static void validateMaterials(Process recipe) {
        var layout = MachineLayout.of(recipe.machine());
        itemSlots(recipe.id(), recipe.itemsIn(), layout.inputItems());
        itemSlots(recipe.id(), recipe.itemsOut(), layout.outputItems());
        if (!recipe.catalyst().isEmpty()) {
            var catalyst = Chemiera.item(recipe.catalyst());
            if (catalyst == null || catalyst == Items.AIR)
                throw new IllegalArgumentException(
                        recipe.id() + " missing catalyst " + recipe.catalyst());
        }
        for (var parts : List.of(recipe.fluidsIn(), recipe.fluidsOut()))
            for (var part : parts) {
                var fluid = Chemiera.fluid(part.id());
                if (fluid == null || fluid == Fluids.EMPTY)
                    throw new IllegalArgumentException(recipe.id() + " missing fluid " + part.id());
            }
    }
}
