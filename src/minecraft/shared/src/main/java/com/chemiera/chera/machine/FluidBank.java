package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.LegacyMaterials;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.material.Fluids;

/** Server-side tank storage. The first four lanes are inlets and the last four are outlets. */
final class FluidBank {
    static final int OUTPUT = 4;
    static final int SIZE = 8;
    static final int CAPACITY = MachineLayout.CAPACITY;
    private final ProcessNode owner;
    private final String[] id = new String[SIZE];
    private final int[] count = new int[SIZE];

    FluidBank(ProcessNode owner) {
        this.owner = owner;
        Arrays.fill(id, "");
    }

    record Snapshot(String[] ids, int[] amounts) {}

    Snapshot copy() {
        return new Snapshot(id.clone(), count.clone());
    }

    void restore(Snapshot snapshot) {
        System.arraycopy(snapshot.ids(), 0, id, 0, SIZE);
        System.arraycopy(snapshot.amounts(), 0, count, 0, SIZE);
    }

    String id(int lane) {
        return id[lane];
    }

    int count(int lane) {
        return count[lane];
    }

    int size() {
        var layout = owner.machineLayout();
        return layout.inputFluids() + layout.outputFluids();
    }

    int lane(int index) {
        if (index < 0 || index >= size()) return -1;
        return index < owner.layout.inputFluids()
                ? index
                : OUTPUT + index - owner.layout.inputFluids();
    }

    int capacity(int lane) {
        if (lane < 0 || lane >= SIZE) return 0;
        boolean expanded = owner.recoveringProfile() || owner.expanded();
        return lane < owner.layout.inputFluids(expanded)
                        || lane >= OUTPUT && lane < OUTPUT + owner.layout.outputFluids(expanded)
                ? CAPACITY
                : 0;
    }

    boolean accepts(int lane, String incoming) {
        if (owner.recoveringProfile()) return false;
        incoming = LegacyMaterials.canonical(incoming);
        if (lane < 0 || lane >= OUTPUT || capacity(lane) == 0 || incoming.isEmpty()) return false;
        if (!id[lane].isEmpty()) return id[lane].equals(incoming);
        for (int i = 0; i < OUTPUT; ++i) if (incoming.equals(id[i])) return false;
        return owner.validFluid(incoming);
    }

    void set(int lane, String fluid, int amount) {
        count[lane] = fluid.isEmpty() ? 0 : Math.max(0, Math.min(amount, CAPACITY));
        id[lane] = count[lane] == 0 ? "" : LegacyMaterials.canonical(fluid);
    }

    int insert(int lane, String incoming, int amount, boolean commit) {
        if (amount <= 0 || !accepts(lane, incoming)) return 0;
        int n = Math.min(amount, CAPACITY - count[lane]);
        if (owner.dispatch != null)
            n = owner.dispatch.dose(LegacyMaterials.canonical(incoming), count[lane], n);
        if (commit && n > 0) set(lane, incoming, count[lane] + n);
        return n;
    }

    int extract(int lane, String filter, int amount, boolean commit) {
        if (owner.recoveringProfile()) return 0;
        if (lane < OUTPUT || amount <= 0 || capacity(lane) == 0) return 0;
        if (!filter.isEmpty() && !id[lane].equals(filter)) return 0;
        int n = Math.min(amount, count[lane]);
        if (commit && n > 0) set(lane, id[lane], count[lane] - n);
        return n;
    }

    int inlet(String fluid) {
        for (int i = 0; i < owner.layout.inputFluids(owner.expanded()); i++) {
            if (id[i].equals(fluid)) return i;
        }
        return -1;
    }

    int outlet(String fluid) {
        int empty = -1;
        for (int i = OUTPUT; i < OUTPUT + owner.layout.outputFluids(owner.expanded()); i++) {
            if (fluid.equals(id[i])) return i;
            if (empty < 0 && count[i] == 0) empty = i;
        }
        return empty;
    }

    boolean enough(List<Part> needs) {
        for (var p : needs) {
            int i = inlet(p.id());
            if (i < 0 || count[i] < p.amount()) return false;
        }
        return true;
    }

    // Each product appears once in a validated recipe. Reserve empty tanks together,
    // otherwise the last free tank could be promised to two different products.
    boolean fits(List<Part> products) {
        int need = 0;
        for (var p : products) {
            var fluid = Chemiera.fluid(p.id());
            if (fluid == null || fluid == Fluids.EMPTY) return false;
            int i = outlet(p.id());
            if (i < 0 || count[i] + p.amount() > CAPACITY) return false;
            if (count[i] == 0) need++;
        }
        for (int i = OUTPUT; i < OUTPUT + owner.layout.outputFluids(owner.expanded()); i++) {
            if (count[i] == 0) need--;
        }
        return need <= 0;
    }
}
