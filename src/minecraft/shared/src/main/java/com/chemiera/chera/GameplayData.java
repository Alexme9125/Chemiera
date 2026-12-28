package com.chemiera.chera;

import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.machine.FieldRules;
import com.chemiera.chera.machine.MachineRules;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Items;

/** Parses winning server resources before the game's new tag membership is available. */
final class GameplayData {
    private GameplayData() {}

    record Source(String id, String location, JsonObject json) {}

    record Pack(List<Source> recipes, Map<String, Map<String, String>> rules) {}

    static Pack read(ResourceManager manager) {
        var recipes = new ArrayList<Source>();
        Map<String, Map<String, String>> rules = new TreeMap<>();
        var folders = new ArrayList<>(Gameplay.FOLDERS);
        folders.add("processes");
        int bytes = 0;
        for (var folder : folders) {
            String prefix = "chera/" + folder;
            var files = manager.listResources(prefix, id -> id.getPath().endsWith(".json"));
            if (files.size() > (folder.equals("processes") ? 2048 : Gameplay.MAX_RULES))
                throw new IllegalArgumentException("Too many Chemiera files in " + folder);
            for (var item : files.entrySet()) {
                var location = item.getKey();
                String path = location.getPath();
                String id =
                        location.getNamespace()
                                + ":"
                                + path.substring(prefix.length() + 1, path.length() - 5);
                String origin = location + " in " + item.getValue().sourcePackId();
                try (var stream = item.getValue().open()) {
                    byte[] data = stream.readNBytes(65537);
                    bytes += data.length;
                    if (bytes > 16 * 1024 * 1024 || data.length > 65536)
                        throw new IllegalArgumentException(
                                "Resource exceeds 64 KiB or total exceeds 16 MiB");
                    var json =
                            JsonParser.parseString(new String(data, StandardCharsets.UTF_8))
                                    .getAsJsonObject();
                    if (!available(json)) continue;
                    if (json.has("disabled")) {
                        var flag = json.getAsJsonPrimitive("disabled");
                        if (!flag.isBoolean())
                            throw new IllegalArgumentException("disabled must be boolean");
                        if (flag.getAsBoolean()) {
                            if (json.size() != 1)
                                throw new IllegalArgumentException(
                                        "Disable must not define other fields");
                        } else json.remove("disabled");
                    }
                    if (folder.equals("processes")) {
                        recipes.add(new Source(id, origin, json));
                    } else {
                        var fields = new TreeMap<String, String>();
                        json.entrySet()
                                .forEach(
                                        entry -> {
                                            if (!entry.getValue().isJsonPrimitive())
                                                throw new IllegalArgumentException(
                                                        "Expected scalar " + entry.getKey());
                                            fields.put(
                                                    entry.getKey(), entry.getValue().getAsString());
                                        });
                        rules.put(folder + "/" + id, Map.copyOf(fields));
                    }
                } catch (IOException | RuntimeException error) {
                    throw new IllegalArgumentException(
                            "Invalid Chemiera file " + origin + " (" + error.getMessage() + ")",
                            error);
                }
            }
        }
        recipes.sort(Comparator.comparing(Source::id));
        return new Pack(List.copyOf(recipes), Map.copyOf(rules));
    }

    private static boolean available(JsonObject json) {
        var mods = json.remove("required_mods");
        if (mods == null) return true;
        boolean loaded = true;
        for (var mod : mods.getAsJsonArray()) {
            if (!mod.isJsonPrimitive()
                    || !mod.getAsJsonPrimitive().isString()
                    || !mod.getAsString().matches("[a-z0-9_]+"))
                throw new IllegalArgumentException("Invalid required mod");
            loaded &= Chemiera.loaded(mod.getAsString());
        }
        return loaded;
    }

    static void validate(Gameplay.State state) {
        MachineRules.validate(state);
        FieldRules.validate(state);
        for (var catalyst : state.catalysts().values()) {
            for (String id : List.of(catalyst.id(), catalyst.spent())) {
                var item = Chemiera.item(id);
                if (item == null || item == Items.AIR)
                    throw new IllegalArgumentException("Missing catalyst item " + id);
            }
        }
    }
}
