package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.VehicleRule;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.LoggerFactory;

/**
 * Optional Java restrictions applied to a single stroke on the logical server. Callbacks receive a
 * read-only description. They can reject work but can never grant permission or replace drops.
 */
public final class VehicleWork {
    private VehicleWork() {}

    /** The operation at the target position. */
    public enum Action {
        DIG,
        FILL,
        LINE,
        COMPACT,
        DUMP
    }

    /** The proposed state is air when breaking, and unchanged when tipping cargo. */
    public record Attempt(
            VehicleRule vehicle,
            UUID entity,
            UUID driver,
            ResourceKey<Level> dimension,
            BlockPos target,
            BlockState original,
            BlockState proposed,
            Action action,
            boolean electric,
            boolean assisted,
            boolean auxiliary) {}

    /** Removes this exact guard. Closing more than once is harmless. */
    @FunctionalInterface
    public interface Registration extends AutoCloseable {
        @Override
        void close();
    }

    private static final class Guard {
        final String id;
        final Predicate<Attempt> policy;
        boolean reported;

        Guard(String id, Predicate<Attempt> policy) {
            this.id = id;
            this.policy = policy;
        }

        boolean permits(Attempt attempt) {
            try {
                return policy.test(attempt);
            } catch (RuntimeException error) {
                if (!reported) {
                    reported = true;
                    LoggerFactory.getLogger("Chemiera")
                            .warn("Vehicle guard {} failed, stopping work", id, error);
                }
                return false;
            }
        }
    }

    private static final CopyOnWriteArrayList<Guard> guards = new CopyOnWriteArrayList<>();

    /**
     * Install once at mod initialization, or close the returned handle at world shutdown. Every
     * registered guard must agree. Returning false or throwing stops the current stroke.
     */
    public static synchronized Registration register(String id, Predicate<Attempt> policy) {
        if (id == null || id.length() > 160 || !id.contains(":") || Chemiera.id(id) == null)
            throw new IllegalArgumentException("Expected a qualified vehicle guard ID");
        for (var guard : guards)
            if (guard.id.equals(id))
                throw new IllegalArgumentException("Duplicate vehicle guard " + id);
        var guard = new Guard(id, Objects.requireNonNull(policy));
        guards.add(guard);
        return () -> guards.remove(guard);
    }

    static boolean permits(
            RigBase vehicle,
            ServerLevel level,
            ServerPlayer player,
            BlockPos target,
            BlockState original,
            BlockState proposed,
            Action action) {
        if (guards.isEmpty()) return true;
        var rule = vehicle.rule();
        if (rule == null) return false;
        var attempt =
                new Attempt(
                        rule,
                        vehicle.getUUID(),
                        player.getUUID(),
                        level.dimension(),
                        target.immutable(),
                        original,
                        proposed,
                        action,
                        vehicle.motor.electric(),
                        vehicle.assist,
                        vehicle.auxiliary);
        for (var guard : guards) if (!guard.permits(attempt)) return false;
        return rule.equals(vehicle.rule())
                && vehicle.isAlive()
                && vehicle.getFirstPassenger() == player
                && player.isAlive()
                && !player.isSpectator()
                && player.mayBuild()
                && level.hasChunkAt(target)
                && level.getBlockState(target) == original;
    }
}
