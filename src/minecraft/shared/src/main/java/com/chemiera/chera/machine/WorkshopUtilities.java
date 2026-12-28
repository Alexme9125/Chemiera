package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog.Process;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContentsProvider;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.WorldPowerPort;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Real FE endpoints, local instruments and water service. No balance is shared across a radio. */
final class WorkshopUtilities {
    static final String CABINET = "power_cabinet",
            METER = "field_meter",
            STATION = "service_station",
            VALVE = "metering_valve";
    static final EnergyGraph.Ports CABINET_PORTS =
            new EnergyGraph.Ports(
                    Set.of(Face.UP, Face.DOWN),
                    Set.of(Face.NORTH, Face.EAST, Face.SOUTH, Face.WEST),
                    false);
    static final Direction[] SIDES = {
        Direction.NORTH,
        Direction.EAST,
        Direction.SOUTH,
        Direction.WEST,
        Direction.UP,
        Direction.DOWN
    };
    static final int[] LIMITS = {1024, 2048, 4096, 0, 128, 256, 512};
    static final int[] FLOWS = {100, 250, 500, 1000, 25, 50};
    static final int[] THRESHOLDS = {0, 5, 10, 20, 25, 50, 75, 90};
    static final int[] RESERVES = {0, 1000, 2000, 4000, 6000};
    static final String WATER = "minecraft:water";
    private final ProcessNode node;
    private final int[] priority = new int[4], limit = new int[4], quota = new int[4];
    private int output, promoted = -1;
    private long measuredAt = Long.MIN_VALUE;
    private int recentFlow, throughput;
    String lastDose = "";
    boolean draining;
    int reading, percent, water, power;
    boolean inhibited = true;
    private long serviceAt = Long.MIN_VALUE;
    long contractAt = Long.MIN_VALUE;

    WorkshopUtilities(ProcessNode node) {
        this.node = node;
    }

    private int setting(int index, int count) {
        return Math.floorMod(node.aux[index], count);
    }

    private int side() {
        return setting(1, node.machine().equals(CABINET) ? 4 : 6);
    }

    private int mode() {
        return switch (node.machine()) {
            case CABINET -> setting(0, 4);
            case STATION -> setting(0, 4);
            case METER -> setting(0, 3);
            default -> 0;
        };
    }

    private int rank(int branch) {
        return (int) (node.aux[2] >>> (2 * branch) & 3);
    }

    private int cap(int branch) {
        return LIMITS[(int) (node.aux[3] >>> (3 * branch) & 7) % LIMITS.length];
    }

    private static long replace(long packed, int offset, int width, int value) {
        return (packed & ~(((1L << width) - 1) << offset)) | (long) value << offset;
    }

    boolean configure(int button) {
        switch (node.machine()) {
            case CABINET -> {
                switch (button) {
                    case 28 -> node.aux[1] = (side() + 1) % 4;
                    case 29 ->
                            node.aux[2] =
                                    replace(node.aux[2], 2 * side(), 2, (rank(side()) + 1) % 4);
                    case 30 -> {
                        int offset = 3 * side();
                        int next = (int) ((node.aux[3] >>> offset & 7) + 1) % LIMITS.length;
                        node.aux[3] = replace(node.aux[3], offset, 3, next);
                    }
                    case 31 -> node.aux[0] = (mode() + 1) % 4;
                    case 32 -> node.aux[4] = (setting(4, 4) + 1) % 4;
                    default -> {
                        return false;
                    }
                }
            }
            case METER -> {
                if (button == 28) node.aux[1] = (side() + 1) % 6;
                else if (button == 29) node.aux[0] = (mode() + 1) % 3;
                else if (button == 30)
                    node.aux[2] = (setting(2, THRESHOLDS.length) + 1) % THRESHOLDS.length;
                else return false;
            }
            case VALVE -> {
                if (button == 28) node.aux[2] = (setting(2, FLOWS.length) + 1) % FLOWS.length;
                else if (button == 29)
                    node.aux[3] = (setting(3, RESERVES.length) + 1) % RESERVES.length;
                else if (button == 30) return release();
                else return false;
            }
            case STATION -> {
                if (button == 28) node.aux[0] = (mode() + 1) % 4;
                else if (button == 29) return release();
                else return false;
            }
            default -> {
                return false;
            }
        }
        node.setChanged();
        return true;
    }

    private boolean release() {
        int count = Math.min(node.inputAmount(0), node.outputRoom(node.inputId(0)));
        if (count == 0) return false;
        node.fillOutput(node.inputId(0), count);
        node.drainInput(0, count);
        return true;
    }

    int value(int field) {
        return switch (field) {
            case 1 -> mode();
            case 2 -> side();
            case 3 ->
                    switch (node.machine()) {
                        case CABINET -> rank(side()) + 1;
                        case VALVE -> FLOWS[setting(2, FLOWS.length)];
                        case METER -> THRESHOLDS[setting(2, THRESHOLDS.length)];
                        default -> 0;
                    };
            case 4 ->
                    node.machine().equals(VALVE)
                            ? RESERVES[setting(3, RESERVES.length)]
                            : cap(side());
            case 5 -> promoted + 1;
            case 6 -> reading & 65535;
            case 7 -> reading >>> 16;
            case 8 -> percent;
            case 9 -> water;
            case 10 -> power;
            case 11 -> setting(4, 4);
            default -> 0;
        };
    }

    void command(boolean busy, boolean publicLoad, boolean low) {
        boolean promote =
                switch (mode()) {
                    case 1 -> busy;
                    case 2 -> low || node.feStored() < node.feCapacity() / 4;
                    case 3 -> publicLoad;
                    default -> false;
                };
        promoted = promote ? setting(4, 4) : -1;
    }

    private void distribute(boolean online) {
        if (!online) promoted = -1;
        for (int i = 0; i < 4; ++i) {
            priority[i] = rank(i);
            limit[i] = cap(i);
        }
        DispatchMath.allocate(node.feStored(), priority, limit, promoted, quota);
        power = output;
        output = 0;
        node.display(power, DispatchMath.MAX_POWER, "", power > 0);
    }

    int allowance(Direction direction) {
        if (node.value(13) != 0) return 0;
        for (int i = 0; i < 4; ++i) if (SIDES[i] == direction) return quota[i];
        return 0;
    }

    int offer() {
        return node.value(13) == 0
                ? (int) Math.min(node.feStored(), DispatchMath.MAX_POWER - output)
                : 0;
    }

    int draw(double amount) {
        if (!Double.isFinite(amount) || amount < 1) return 0;
        int taken = Math.min(offer(), (int) amount);
        if (!node.spend(taken)) return 0;
        output += taken;
        return taken;
    }

    void tick(ServerLevel level, WorkshopControl control) {
        boolean online = control.linked(level);
        control.status = control.token != 0 && !online ? WorkshopControl.OFFLINE : 0;
        switch (node.machine()) {
            case CABINET -> distribute(online);
            case STATION -> serve(level, control);
            case METER -> measure(level, control);
            case VALVE -> pump(level, control);
        }
    }

    private void measure(ServerLevel level, WorkshopControl control) {
        BlockPos pos = node.getBlockPos().relative(SIDES[side()]);
        BlockEntity target = level.hasChunkAt(pos) ? level.getBlockEntity(pos) : null;
        long amount = 0, maximum = 0;
        boolean powered = node.spend(1);
        if (powered) {
            if (mode() == 0 && target instanceof WorldPowerPort port) {
                amount = port.feStored();
                maximum = port.feCapacity();
            } else if (mode() == 1 && target instanceof FluidContentsProvider source) {
                for (var tank : source.fluidContents()) {
                    amount += tank.amount();
                    maximum += tank.capacity();
                }
            } else if (mode() == 2
                    && target instanceof ProcessNode valve
                    && VALVE.equals(valve.machine())) {
                amount = valve.dispatch.utilities.recentFlow;
                maximum = 20L * FLOWS[valve.dispatch.utilities.setting(2, FLOWS.length)];
            }
        }
        reading = (int) Math.max(0, Math.min(Integer.MAX_VALUE, amount));
        percent = maximum == 0 ? 0 : (int) Math.min(100, amount * 100.0 / maximum);
        inhibited = !powered || maximum == 0 || percent < THRESHOLDS[setting(2, THRESHOLDS.length)];
        if (!powered) control.status = WorkshopControl.POWER;
        else if (maximum == 0) control.status = WorkshopControl.UNBOUND;
        else if (inhibited) control.status = WorkshopControl.HOLD;
        node.display(percent, 100, "", powered && maximum > 0);
    }

    private void pump(ServerLevel level, WorkshopControl control) {
        if (measuredAt == Long.MIN_VALUE || level.getGameTime() - measuredAt >= 20) {
            measuredAt = level.getGameTime();
            recentFlow = throughput;
            throughput = 0;
        }
        reading = recentFlow;
        if (control.token == 0 && !closed(level)) {
            String fluid = node.inputId(0);
            int amount = Math.min(available(), node.outputRoom(fluid));
            if (amount > 0 && node.spend(4)) {
                node.fillOutput(fluid, amount);
                node.drainInput(0, amount);
                throughput += amount;
            }
        }
        node.display(
                reading, 20 * FLOWS[setting(2, FLOWS.length)], "", throughput > 0 || reading > 0);
    }

    private int freeLiquid() {
        int reserve = RESERVES[setting(3, RESERVES.length)];
        return Math.max(0, node.inputAmount(0) - reserve);
    }

    int liquidFor(ProcessNode worker, String fluid) {
        return fluid.equals(node.inputId(0)) && valveFace(worker, true) != null ? freeLiquid() : 0;
    }

    private int available() {
        return Math.min(FLOWS[setting(2, FLOWS.length)], freeLiquid());
    }

    private boolean closed(ServerLevel level) {
        return node.value(13) != 0 || level.hasNeighborSignal(node.getBlockPos());
    }

    private Direction valveFace(ProcessNode worker, boolean supply) {
        for (Direction face : SIDES) {
            if (!node.getBlockPos().relative(face).equals(worker.getBlockPos())) continue;
            if (!MachineAccess.permits(node, face, MachineAccess.Channel.FLUID, !supply)
                    || !MachineAccess.permits(
                            worker, face.getOpposite(), MachineAccess.Channel.FLUID, supply))
                return null;
            return face;
        }
        return null;
    }

    // A return is complete only once a real pipe or container has cleared the dedicated outlet.
    boolean returning(ProcessNode worker) {
        return node.getBlockPos().distManhattan(worker.getBlockPos()) == 1
                && node.tanks.count(FluidBank.OUTPUT) != 0;
    }

    boolean blocksRefill(String fluid) {
        return draining && lastDose.equals(fluid);
    }

    // Only a valve that actually supplied the previous fluid can have a changeover
    // residue. Leave unused stock in other valves alone, including on first start.
    boolean changeFluid(ServerLevel level, ProcessNode worker, Process recipe) {
        if (lastDose.isEmpty() || node.getBlockPos().distManhattan(worker.getBlockPos()) != 1)
            return false;
        for (var part : recipe.fluidsIn()) {
            if (!lastDose.equals(part.id())) continue;
            if (draining) {
                draining = false;
                node.setChanged();
            }
            return false;
        }
        if (!lastDose.equals(node.inputId(0))) return false;
        if (!draining) {
            draining = true;
            node.setChanged();
        }
        int amount = node.inputAmount(0);
        if (closed(level) || amount > node.outputRoom(lastDose) || !node.spend(4)) return true;
        node.fillOutput(lastDose, amount);
        node.drainInput(0, amount);
        throughput += amount;
        return true;
    }

    boolean reclaim(ServerLevel level, ProcessNode worker, int lane) {
        if (worker.reserved()
                || closed(level)
                || returning(worker)
                || valveFace(worker, false) == null) return false;
        int amount = worker.inputAmount(lane);
        String fluid = worker.inputId(lane);
        if (amount <= 0 || amount > node.outputRoom(fluid) || !node.spend(4)) return false;
        worker.drainInput(lane, amount);
        node.fillOutput(fluid, amount);
        throughput += amount;
        return true;
    }

    void feed(ServerLevel level, ProcessNode worker, Process recipe) {
        if (worker.reserved()
                || closed(level)
                || returning(worker)
                || valveFace(worker, true) == null
                || available() <= 0) return;
        for (var part : recipe.fluidsIn()) {
            if (!part.id().equals(node.inputId(0))) continue;
            int lane = worker.tanks.inlet(part.id());
            int need = part.amount() - (lane < 0 ? 0 : worker.inputAmount(lane));
            if (need <= 0) return;
            for (int i = 0; i < worker.layout.inputFluids(); i++) {
                int moved = worker.tanks.insert(i, part.id(), Math.min(need, available()), false);
                if (moved > 0 && node.spend(4)) {
                    worker.tanks.insert(i, part.id(), moved, true);
                    node.drainInput(0, moved);
                    lastDose = part.id();
                    draining = false;
                    worker.setChanged();
                    throughput += moved;
                    return;
                }
            }
        }
    }

    private void serve(ServerLevel level, WorkshopControl control) {
        int before = node.inputAmount(0);
        long energy = node.feStored();
        water = power = 0;
        if (mode() == 0 || mode() == 3) deliver(level);
        if (before != node.inputAmount(0) || energy != node.feStored())
            contractAt = level.getGameTime();
        if ((level.getGameTime() + node.getBlockPos().asLong()) % 20 == 0) {
            if (mode() == 0 || mode() == 1) {
                for (Direction direction : SIDES) {
                    BlockPos pos = node.getBlockPos().relative(direction);
                    if (node.inputAmount(0) < 50 || !level.hasChunkAt(pos)) continue;
                    if (level.getBlockEntity(pos) instanceof ProcessNode worker
                            && worker.reserved()
                            && worker.value(8) == ProcessNode.RUNNING
                            && worker.waterBoostUntil <= level.getGameTime()
                            && node.spend(160)) {
                        node.drainInput(0, 50);
                        worker.waterBoostUntil = level.getGameTime() + 20;
                        serviceAt = level.getGameTime();
                    }
                }
            }
            if (mode() == 0 || mode() == 2) irrigate(level);
        }
        water = before - node.inputAmount(0);
        power = (int) (energy - node.feStored());
        if (water > 0 || power > 0) serviceAt = level.getGameTime();
        if (energy == 0 && before == 0) control.status = WorkshopControl.POWER;
        node.display(
                node.inputAmount(0), FluidBank.CAPACITY, "", serviceAt >= level.getGameTime() - 20);
    }

    private void irrigate(ServerLevel level) {
        if (node.inputAmount(0) < 100 || node.feStored() < 64) return;
        BlockPos origin = node.getBlockPos();
        for (int i = 0; i < 12; i++) {
            int tile = level.getRandom().nextInt(81);
            var pos = origin.offset(tile % 9 - 4, 0, tile / 9 - 4);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropBlock)
                    || !state.hasProperty(BlockStateProperties.AGE_7)) continue;
            int age = state.getValue(BlockStateProperties.AGE_7);
            if (age < 7
                    && level.setBlock(
                            pos, state.setValue(BlockStateProperties.AGE_7, age + 1), 2)) {
                node.spend(64);
                node.drainInput(0, 100);
                return;
            }
        }
    }

    // Optional link to Monetera. The receiver atomically accounts only the accepted amounts.
    private static final ClassValue<Optional<Method>> SERVICE =
            new ClassValue<>() {
                @Override
                protected Optional<Method> computeValue(Class<?> type) {
                    try {
                        return Optional.of(
                                type.getMethod(
                                        "offerMunicipalService",
                                        long.class,
                                        int.class,
                                        long.class));
                    } catch (NoSuchMethodException | SecurityException unavailable) {
                        return Optional.empty();
                    }
                }
            };

    private void deliver(ServerLevel level) {
        long offered = Math.min(512, node.feStored());
        int fluid = Math.min(20, node.inputAmount(0));
        if (offered == 0 && fluid == 0) return;
        var hub = Chemiera.block("mnera:cooperation_hub");
        if (hub == Blocks.AIR) return;
        for (Direction face : SIDES) {
            BlockPos at = node.getBlockPos().relative(face);
            if (!level.hasChunkAt(at) || !level.getBlockState(at).is(hub)) continue;
            BlockEntity receiver = level.getBlockEntity(at);
            if (receiver == null) continue;
            var method = SERVICE.get(receiver.getClass());
            if (method.isEmpty()) continue;
            long fe =
                    MachineAccess.permits(node, face, MachineAccess.Channel.ENERGY, false)
                            ? offered
                            : 0;
            int waterMb =
                    MachineAccess.permits(node, face, MachineAccess.Channel.FLUID, false)
                            ? fluid
                            : 0;
            try {
                Object result = method.get().invoke(receiver, fe, waterMb, level.getGameTime());
                if (result instanceof long[] used && used.length >= 2) {
                    node.spend((int) Math.max(0, Math.min(fe, used[0])));
                    node.drainInput(0, (int) Math.max(0, Math.min(waterMb, used[1])));
                }
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // A missing/incompatible optional integration must never debit a local balance.
            }
            return;
        }
    }
}
