package com.chemiera.chera.machine;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;

/** A missing machine rule must not erase a batch that the current catalog cannot describe. */
final class SuspendedBatch {
    private final Map<String, Long> numbers = new HashMap<>();
    private final Map<String, String> keys = new HashMap<>();

    static SuspendedBatch capture(ProcessNode node) {
        var saved = new SuspendedBatch();
        node.writeBatch(saved.numbers::put, saved.keys::put);
        return saved;
    }

    static SuspendedBatch load(ToLongFunction<String> number, Function<String, String> text) {
        var saved = new SuspendedBatch();
        for (String key : new String[] {"Choice", "HeldProcess", "Operation"}) {
            String value = text.apply(key);
            if (value != null && !value.isEmpty()) saved.keys.put(key, value);
        }
        if (saved.running())
            for (String key :
                    new String[] {
                        "OperationKey",
                        "Progress",
                        "Seed",
                        "BatchHeat",
                        "BatchPressure",
                        "Activity",
                        "CatalystKey"
                    }) saved.numbers.put(key, number.applyAsLong(key));
        return saved;
    }

    boolean running() {
        return keys.containsKey("Operation");
    }

    String choice() {
        return keys.getOrDefault("Choice", "");
    }

    int progress() {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, numbers.getOrDefault("Progress", 0L)));
    }

    void write(ObjLongConsumer<String> number, BiConsumer<String, String> text) {
        numbers.forEach(number::accept);
        keys.forEach(text);
    }

    void restore(ProcessNode node) {
        node.readBatch(key -> numbers.getOrDefault(key, 0L), key -> keys.getOrDefault(key, ""));
    }
}
