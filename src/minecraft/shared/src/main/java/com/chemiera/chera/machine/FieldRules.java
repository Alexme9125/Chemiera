package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.RecoveryRule;
import com.chemiera.chera.data.OilField;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/** Live registry validation and insertion predicates for finite oil recovery. */
public final class FieldRules {
    private FieldRules() {}

    /** Check real materials, item stack limits and vehicle items before publishing the snapshot. */
    public static void validate(Gameplay.State state) {
        for (var vehicle : state.vehicles().keySet())
            if (Chemiera.item(vehicle) == Items.AIR)
                throw new IllegalArgumentException("Missing engineering vehicle " + vehicle);
        for (var method : state.recovery().values()) {
            if (method.count() != 0) {
                var stack = Chemiera.stack(method.materialItem(), 1);
                if (stack.isEmpty() || method.count() > 2 * stack.getMaxStackSize())
                    throw new IllegalArgumentException(
                            "Invalid oil recovery item or count " + method.id());
            }
            if (method.amount() != 0 && Chemiera.fluid(method.materialFluid()) == Fluids.EMPTY)
                throw new IllegalArgumentException("Missing oil recovery fluid " + method.id());
        }
    }

    static boolean acceptsItem(String id) {
        if (id.isEmpty()) return false;
        for (var rule : Gameplay.current().recovery().values())
            if (rule.materialItem().equals(id)) return true;
        return false;
    }

    static boolean acceptsFluid(String id) {
        if (id.isEmpty()) return false;
        for (var rule : Gameplay.current().recovery().values())
            if (rule.materialFluid().equals(id)) return true;
        return false;
    }

    private static boolean supplied(ProcessNode node, RecoveryRule rule) {
        if (rule.amount() > 0
                && (!rule.materialFluid().equals(node.inputId(0))
                        || node.inputAmount(0) < rule.amount())) return false;
        int need = rule.count();
        for (int i = 0; i < 2 && need > 0; i++)
            if (rule.materialItem().equals(node.itemId(i))) need -= node.getItem(i).getCount();
        return need <= 0;
    }

    private static void consume(ProcessNode node, RecoveryRule rule) {
        int need = rule.count();
        for (int i = 0; i < 2 && need > 0; i++)
            if (rule.materialItem().equals(node.itemId(i)))
                need -= node.removeItem(i, need).getCount();
        if (rule.amount() > 0) node.drainInput(0, rule.amount());
    }

    private static boolean report(
            ProcessNode node, int progress, int duration, String status, boolean running) {
        node.display(progress, duration, status, running);
        if (running) node.setChanged();
        return false;
    }

    /**
     * Advances one recovery tick on an installed pump and an empty, caller-owned reservoir. Call on
     * the server thread after checking the well. Returns true on completion only, so the storage
     * owner can persist the new volume and consumed ID together.
     */
    public static boolean treat(ProcessNode node, OilField field) {
        if (!(node.getLevel() instanceof ServerLevel level)
                || !level.getServer().isSameThread()
                || !node.machine().equals("pumpjack")
                || field.remaining() != 0
                || node.isRemoved()
                || !level.hasChunkAt(node.getBlockPos())
                || level.getBlockEntity(node.getBlockPos()) != node) return false;
        long now = level.getGameTime(), bore = node.getBlockPos().asLong();
        long[] state = node.aux;
        var rules = Gameplay.current().recovery().values();
        RecoveryRule method = null;
        boolean spent = false;
        for (var candidate : rules) {
            if (!supplied(node, candidate)) continue;
            if (field.spent(candidate.id())) {
                spent = true;
                continue;
            }
            if (method == null || RecoveryRule.ORDER.compare(candidate, method) < 0)
                method = candidate;
        }
        if (method == null) return report(node, 0, 1, spent ? "used" : "treat", false);
        long marker = method.executionKey();
        long round = 1L + field.passes();
        if (state[3] != marker
                || state[4] != 0 && state[4] != round
                || state[2] < 0
                || state[2] >= method.ticks()) {
            state[2] = 0;
            state[3] = marker;
            node.setChanged();
        }
        state[4] = round;
        int duration = method.ticks();
        if (node.feStored() < method.fePerTick())
            return report(node, (int) state[2], duration, "power", false);
        if (!field.reserve(now, bore, method)) return report(node, 0, 1, "busy", false);
        if (!node.spend(method.fePerTick()))
            return report(node, (int) state[2], duration, "power", false);
        if (++state[2] >= duration && field.recover(now, bore, method)) {
            consume(node, method);
            state[2] = 0;
            state[3] = 0;
            state[4] = 0;
            node.setChanged();
            report(node, duration, duration, "restored", true);
            return true;
        }
        return report(node, (int) state[2], duration, "inject", true);
    }
}
