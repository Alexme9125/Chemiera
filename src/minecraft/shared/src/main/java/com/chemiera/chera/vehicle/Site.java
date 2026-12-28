package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.VehicleRule;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One paid edit per actuator stroke; no block access before the chunk/permission checks. */
final class Site {
    enum Result {
        DONE,
        CLEAR,
        STOP
    }

    private static final List<Item> SOIL =
            List.of(
                    Items.DIRT,
                    Items.GRAVEL,
                    Items.COBBLESTONE,
                    Items.SAND,
                    Items.COBBLED_DEEPSLATE);

    private Site() {}

    private static BlockPos pos(double x, double y, double z) {
        return new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    private static Direction forward(RigBase r) {
        return switch (Math.floorMod(Math.round(r.getYRot() / 90f), 4)) {
            case 1 -> Direction.WEST;
            case 2 -> Direction.NORTH;
            case 3 -> Direction.EAST;
            default -> Direction.SOUTH;
        };
    }

    private static BlockPos point(RigBase r, ServerLevel level, ServerPlayer p, VehicleRule rule) {
        if (r.kind != Plant.DIGGER)
            return pos(r.getX(), r.getY() + .1, r.getZ()).relative(forward(r), 2);
        double a = Math.toRadians(r.getYRot() + r.aim());
        double range = rule.armLength(r.offset);
        double pitch = Math.toRadians(Math.min(64, Math.max(-40, p.getXRot())));
        Vec3 start = new Vec3(r.getX(), r.getY() + 2.08, r.getZ());
        Vec3 end =
                start.add(
                        -Math.sin(a) * range,
                        Math.max(-4.5, Math.min(2.5, -Math.tan(pitch) * range)),
                        Math.cos(a) * range);
        if (r.auxiliary) end = new Vec3(end.x, r.getY() + 1.2, end.z);
        BlockPos target = pos(end.x, end.y, end.z);
        if (!level.hasChunkAt(target)) return target;
        // Only traverse loaded positions. Nearest surface prevents excavating through walls.
        if (!level.hasChunkAt(pos(start.x, start.y, end.z))
                || !level.hasChunkAt(pos(end.x, start.y, start.z))) return null;
        var ray =
                level.clip(
                        new ClipContext(
                                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (ray.getType() == HitResult.Type.BLOCK) return ray.getBlockPos();
        if (!r.assist || r.auxiliary) return target;
        for (int y = 0; y <= 3; y++)
            if (!level.getBlockState(target.below(y)).isAir()) return target.below(y);
        return target;
    }

    static void preview(RigBase r, ServerLevel level, ServerPlayer p, VehicleRule rule) {
        var target = point(r, level, p, rule);
        if (target == null || !level.hasChunkAt(target)) return;
        var side = forward(r).getClockWise();
        if (r.kind == Plant.DIGGER) {
            mark(level, p, target);
        } else if (r.kind == Plant.BORER) {
            int radius = rule.radius() + (r.auxiliary ? 1 : 0);
            for (int x : new int[] {-radius, radius}) {
                mark(level, p, target.relative(side, x).above(rule.radius() + radius));
                mark(level, p, target.relative(side, x).above(rule.radius() - radius));
            }
        } else {
            int y =
                    r.kind == Plant.ROLLER
                            ? 0
                            : ((r.assist ? r.grade : target.getY()) + r.offset - target.getY());
            mark(level, p, target.relative(side, -rule.radius()).above(y));
            mark(level, p, target.relative(side, rule.radius()).above(y));
        }
    }

    private static void mark(ServerLevel l, ServerPlayer p, BlockPos at) {
        if (l.hasChunkAt(at)) RigNative.mark(l, p, at);
    }

    private static Result stop(RigBase r, String msg) {
        r.brake(msg);
        return Result.STOP;
    }

    static Result operate(RigBase r, ServerLevel level, ServerPlayer p, VehicleRule rule) {
        if (!p.mayBuild()
                || p.isSpectator()
                || !p.isAlive()
                || r.getFirstPassenger() != p
                || !r.isAlive()
                || !rule.equals(r.rule())) return stop(r, "protected");
        var center = point(r, level, p, rule);
        if (center == null || !level.hasChunkAt(center)) return stop(r, "unloaded");
        var side = forward(r).getClockWise();
        return switch (r.kind) {
            case DIGGER ->
                    r.auxiliary
                            ? dump(r, level, p, center)
                            : change(r, level, p, center, null, null, false);
            case BORER -> bore(r, level, p, center, side, rule.radius());
            case DOZER -> levelGround(r, level, p, center, side, rule.radius());
            case ROLLER -> compact(r, level, p, center, side, rule.radius());
        };
    }

    private static Result dump(RigBase r, ServerLevel level, ServerPlayer p, BlockPos at) {
        if (!mayTouch(level, p, at)) return stop(r, "protected");
        var state = level.getBlockState(at);
        if (!state.isAir()) return stop(r, "blocked");
        for (int i = 0; i < r.hold.getContainerSize(); i++) {
            var stack = r.hold.getItem(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) continue;
            if (!VehicleWork.permits(r, level, p, at, state, state, VehicleWork.Action.DUMP))
                return stop(r, "protected");
            var drop =
                    new ItemEntity(
                            level, at.getX() + .5, at.getY() + .2, at.getZ() + .5, stack.copy());
            drop.setDefaultPickUpDelay();
            if (!level.addFreshEntity(drop)) return stop(r, "blocked");
            r.hold.removeItemNoUpdate(i);
            r.hold.setChanged();
            return Result.DONE;
        }
        return stop(r, "cargo");
    }

    private static Result bore(
            RigBase r, ServerLevel l, ServerPlayer p, BlockPos base, Direction side, int inner) {
        int radius = inner + (r.auxiliary ? 1 : 0);
        // Reject a hazardous cross-section before working on any cell of the slice.
        for (int h = inner + radius; h >= inner - radius; h--)
            for (int x = -radius; x <= radius; x++) {
                var at = base.relative(side, x).above(h);
                if (!l.hasChunkAt(at)) return stop(r, "unloaded");
                if (!mayTouch(l, p, at)) return stop(r, "protected");
                var state = l.getBlockState(at);
                if (!state.getFluidState().isEmpty()) return stop(r, "fluid");
                if (state.isAir()) continue;
                if (r.auxiliary
                        && (Math.abs(x) == radius || Math.abs(h - inner) == radius)
                        && state.is(Chemiera.block("tunnel_segment"))) continue;
                if (!diggable(l, at, state)) return stop(r, "blocked");
            }
        for (int h = 2 * inner; h >= 0; h--)
            for (int x = -inner; x <= inner; x++) {
                var at = base.relative(side, x).above(h);
                if (!l.getBlockState(at).isAir()) return change(r, l, p, at, null, null, false);
            }
        if (r.auxiliary) {
            var lining = Chemiera.block("tunnel_segment");
            for (int h = inner + radius; h >= inner - radius; h--)
                for (int x = -radius; x <= radius; x++) {
                    if (Math.abs(x) != radius && Math.abs(h - inner) != radius) continue;
                    var at = base.relative(side, x).above(h);
                    if (!l.getBlockState(at).is(lining))
                        return change(
                                r, l, p, at, lining.defaultBlockState(), lining.asItem(), false);
                }
        }
        return Result.CLEAR;
    }

    private static Result levelGround(
            RigBase r, ServerLevel l, ServerPlayer p, BlockPos center, Direction side, int radius) {
        int desired = (r.assist ? r.grade : center.getY()) + r.offset;
        if (Math.abs(desired - center.getY()) > 2) return stop(r, "grade");
        BlockPos top = new BlockPos(center.getX(), desired, center.getZ());
        for (int h = 1; h >= 0; h--)
            for (int x = -radius; x <= radius; x++) {
                var at = top.relative(side, x).above(h);
                if (!l.hasChunkAt(at)) return stop(r, "unloaded");
                var state = l.getBlockState(at);
                if (state.isAir()) continue;
                if (!ground(state)) return stop(r, "blocked");
                return change(r, l, p, at, null, null, false);
            }
        if (r.assist || r.auxiliary)
            for (int x = -radius; x <= radius; x++) {
                var at = top.relative(side, x).below();
                if (!l.hasChunkAt(at)) return stop(r, "unloaded");
                if (!l.getBlockState(at).isAir()) continue;
                if (l.getBlockState(at.below(3)).isAir()
                        && l.getBlockState(at.below(2)).isAir()
                        && l.getBlockState(at.below()).isAir()) return stop(r, "grade");
                while (l.getBlockState(at.below()).isAir()) at = at.below();
                for (Item item : SOIL)
                    if (find(r.hold, item) >= 0) {
                        return change(
                                r,
                                l,
                                p,
                                at,
                                ((BlockItem) item).getBlock().defaultBlockState(),
                                item,
                                false);
                    }
                return stop(r, "fill");
            }
        return Result.CLEAR;
    }

    private static Result compact(
            RigBase r, ServerLevel l, ServerPlayer p, BlockPos center, Direction side, int radius) {
        for (int x = -radius; x <= radius; x++) {
            var at = center.relative(side, x).below();
            if (!l.hasChunkAt(at)) return stop(r, "unloaded");
            var s = l.getBlockState(at);
            if (s.is(Chemiera.block("asphalt"))) continue;
            if (r.auxiliary && s.is(Blocks.DIRT_PATH)) continue;
            if (!ground(s)) return stop(r, "grade");
            var product = r.auxiliary ? Blocks.DIRT_PATH : Chemiera.block("asphalt");
            if (!l.getBlockState(at.above()).isAir()) return stop(r, "blocked");
            return change(
                    r,
                    l,
                    p,
                    at,
                    product.defaultBlockState(),
                    r.auxiliary ? null : Chemiera.item("asphalt_mix"),
                    true);
        }
        return Result.CLEAR;
    }

    private static int find(SimpleContainer inventory, Item item) {
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (inventory.getItem(i).is(item)) return i;
        return -1;
    }

    private static boolean mayTouch(ServerLevel l, ServerPlayer p, BlockPos at) {
        return l.getWorldBorder().isWithinBounds(at)
                && !l.isOutsideBuildHeight(at)
                && l.mayInteract(p, at)
                && l.getBlockEntity(at) == null;
    }

    private static boolean ground(BlockState state) {
        return state.is(Blocks.GRAVEL)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MUD)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.COBBLED_DEEPSLATE);
    }

    private static boolean diggable(ServerLevel l, BlockPos at, BlockState s) {
        if (!s.getFluidState().isEmpty()
                || s.getDestroySpeed(l, at) < 0
                || l.getBlockEntity(at) != null) return false;
        if (ground(s)
                || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.BASE_STONE_NETHER)
                || s.is(BlockTags.SAND)) return true;
        if (s.is(Blocks.TUFF)
                || s.is(Blocks.CALCITE)
                || s.is(Blocks.DRIPSTONE_BLOCK)
                || s.is(Blocks.SANDSTONE)
                || s.is(Blocks.RED_SANDSTONE)
                || s.is(Blocks.END_STONE)
                || s.is(Blocks.OBSIDIAN)
                || s.is(Blocks.SNOW_BLOCK)
                || s.is(Blocks.SNOW)
                || s.is(Blocks.SOUL_SOIL)
                || s.is(Blocks.SOUL_SAND)) return true;
        return RigNative.ore(s);
    }

    private static SimpleContainer trial(RigBase rig, int supply, List<ItemStack> drops) {
        var next = new SimpleContainer(RigBase.CARGO_SIZE);
        for (int i = 0; i < RigBase.CARGO_SIZE; i++) next.setItem(i, rig.hold.getItem(i).copy());
        if (supply >= 0) next.removeItem(supply, 1);
        for (var drop : drops)
            if (!drop.isEmpty() && !next.addItem(drop.copy()).isEmpty()) return null;
        return next;
    }

    private static Result change(
            RigBase r,
            ServerLevel l,
            ServerPlayer p,
            BlockPos at,
            BlockState replacement,
            Item consumed,
            boolean compaction) {
        if (!l.hasChunkAt(at)) return stop(r, "unloaded");
        if (!mayTouch(l, p, at)) return stop(r, "protected");
        var s = l.getBlockState(at);
        if (!s.getFluidState().isEmpty()) return stop(r, "fluid");
        if (s.isAir() && replacement == null) return Result.CLEAR;
        if (!s.isAir() && !diggable(l, at, s)) return stop(r, "blocked");
        int supply = consumed == null ? -1 : find(r.hold, consumed);
        if (consumed != null && supply < 0)
            return stop(r, r.kind == Plant.BORER ? "lining" : "mix");
        if (replacement != null
                && (!replacement.canSurvive(l, at)
                        || !l.isUnobstructed(
                                replacement,
                                at,
                                net.minecraft.world.phys.shapes.CollisionContext.empty())))
            return stop(r, "blocked");
        var action =
                replacement == null
                        ? VehicleWork.Action.DIG
                        : compaction
                                ? VehicleWork.Action.COMPACT
                                : r.kind == Plant.BORER
                                        ? VehicleWork.Action.LINE
                                        : VehicleWork.Action.FILL;
        if (!VehicleWork.permits(
                r,
                l,
                p,
                at,
                s,
                replacement == null ? Blocks.AIR.defaultBlockState() : replacement,
                action)) return stop(r, "protected");
        var drops =
                s.isAir() || compaction
                        ? List.<ItemStack>of()
                        : Block.getDrops(s, l, at, null, p, new ItemStack(Items.NETHERITE_PICKAXE));
        var next = trial(r, supply, drops);
        if (next == null) return stop(r, "full");
        if (!s.isAir() && !RigNative.breakAllowed(l, p, at, s)) return stop(r, "protected");
        if (!r.isAlive()
                || r.getFirstPassenger() != p
                || l.getBlockState(at) != s
                || !l.hasChunkAt(at)) return stop(r, "blocked");
        if (replacement == null) {
            if (!l.removeBlock(at, false)) return stop(r, "blocked");
        } else if (!RigNative.place(l, p, at, replacement)) return stop(r, "protected");
        for (int i = 0; i < RigBase.CARGO_SIZE; i++) r.hold.setItem(i, next.getItem(i));
        r.hold.setChanged();
        l.sendParticles(
                ParticleTypes.POOF,
                at.getX() + .5,
                at.getY() + .7,
                at.getZ() + .5,
                4,
                .22,
                .22,
                .22,
                .04);
        return Result.DONE;
    }
}
