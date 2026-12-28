package com.chemiera.chera.machine;

import com.chemiera.chera.api.RecoveryRule;
import com.chemiera.chera.data.OilField;
import java.util.*;

/**
 * Loader-neutral oil save. Format 1 is unchanged until an addon pass actually succeeds. Format 2
 * adds a dictionary of the exact ASCII resource keys and the indices used in each field. The global
 * dictionary exists only on disk and never depends on currently installed data packs.
 */
record ReservoirArchive(Map<Long, OilField> fields, Set<Long> bores) {
    long[] encode() {
        Map<String, Integer> keys = new TreeMap<>();
        long length = 2L + 5L * fields.size() + bores.size();
        for (var field : fields.values()) {
            for (String id : field.history()) keys.put(id, 0);
            length += field.passes() - Integer.bitCount(field.used());
        }
        boolean extended = !keys.isEmpty();
        if (extended) {
            length += 1L + fields.size();
            int index = 0;
            for (var entry : keys.entrySet()) {
                entry.setValue(index++);
                length += 1 + (entry.getKey().length() + 7) / 8;
            }
        }
        long[] a = new long[Math.toIntExact(length)];
        a[0] = extended ? 2 : 1;
        a[1] = fields.size();
        int n = 2;
        if (extended) {
            a[n++] = keys.size();
            for (var id : keys.keySet()) {
                a[n++] = id.length();
                for (int i = 0; i < id.length(); i++)
                    a[n + (i >> 3)] |= (long) id.charAt(i) << ((i & 7) * 8);
                n += (id.length() + 7) / 8;
            }
        }
        for (var pair : fields.entrySet()) {
            var f = pair.getValue();
            a[n++] = pair.getKey();
            a[n++] = f.initial();
            a[n++] = f.remaining();
            a[n++] = f.used();
            a[n++] = f.tranche();
            if (extended) {
                var used = new TreeSet<>(f.history());
                a[n++] = used.size();
                for (String id : used) a[n++] = keys.get(id);
            }
        }
        for (long bore : bores) a[n++] = bore;
        return a;
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid oilfield archive");
    }

    private static final class Reader {
        final long[] data;
        int position;

        Reader(long[] data) {
            this.data = data;
        }

        long read() {
            require(position < data.length);
            return data[position++];
        }

        int number(int maximum) {
            long n = read();
            require(n >= 0 && n <= maximum);
            return (int) n;
        }

        String name() {
            int length = number(160);
            StringBuilder id = new StringBuilder(length);
            for (int n = 0; n < length; n += 8) {
                long packed = read();
                for (int k = n; k < n + 8 && k < length; k++) {
                    id.append((char) (packed & 255));
                    packed >>>= 8;
                }
                require(packed == 0);
            }
            return RecoveryRule.historyKey(id.toString());
        }
    }

    static ReservoirArchive decode(long[] data) {
        var reader = new Reader(data);
        long version = reader.read();
        require(version == 1 || version == 2);
        int fields = reader.number(data.length / 5);
        List<String> dictionary = new ArrayList<>();
        if (version == 2) {
            int count = reader.number(data.length / 2);
            var distinct = new HashSet<String>();
            for (int i = 0; i < count; i++) {
                String id = reader.name();
                require(distinct.add(id));
                dictionary.add(id);
            }
        }
        var result = new ReservoirArchive(new TreeMap<>(), new TreeSet<>());
        for (int i = 0; i < fields; i++) {
            long key = reader.read();
            int initial = reader.number(Integer.MAX_VALUE);
            int remaining = reader.number(initial);
            int mask = reader.number(7);
            int tranche = reader.number(initial);
            List<String> history = new ArrayList<>();
            if (version == 2) {
                int entries = reader.number(dictionary.size());
                for (int j = 0; j < entries; j++)
                    history.add(dictionary.get(reader.number(dictionary.size() - 1)));
            }
            var field = new OilField(initial, remaining, mask, tranche, history);
            require(result.fields.putIfAbsent(key, field) == null);
        }
        while (reader.position < data.length) require(result.bores.add(reader.read()));
        return result;
    }
}
