package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.machine.ProcessMath.Forecast;
import com.chemiera.chera.machine.ProcessMath.Settings;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.ProcessingSlots;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.logistics.FluidContentsProvider;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.FeItems;
import com.machinera.mhera.power.FeTransfer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * A controller owns its inventory, FE and all tank contents. A batch reserves the operating point
 * and its chance seed, never consuming partial inputs or emitting partial results.
 */
public final class ProcessNode extends MachineHost
        implements ProcessingSlots,
                MachineAccessTarget,
                WorldPowerPort,
                FluidContentsProvider,
                MenuProvider {
    static final int OUTPUT = 6,
            CATALYST = 12,
            TANK_UPGRADE = 13,
            TRAY_UPGRADE = 14,
            BATTERY = 15,
            SIZE = 16;
    static final int IDLE = 0,
            RUNNING = 1,
            NO_ENERGY = 2,
            NO_ROOM = 3,
            NEED_TANK = 4,
            NEED_TRAY = 5,
            NEED_CATALYST = 6,
            PAUSED = 7,
            INCOMPLETE = 8,
            NEED_INPUT = 9,
            EXHAUSTED = 10,
            UNAVAILABLE = 11,
            PROFILE_REMOVED = 12,
            PROFILE_CONFLICT = 13,
            MANAGED = 18,
            OIL = 20;
    static final int CAPACITY = 2_000_000;
    static final String FLUID_EXPANSION = "mhera:fluid_tank_expansion_upgrade";
    static final String TRAY = "mhera:item_tray_upgrade";
    private static final EnergyGraph.Ports PORTS =
            new EnergyGraph.Ports(Set.copyOf(EnumSet.allOf(Face.class)), Set.of(), false);
    private final String frame;
    private String name;
    private int[] automation;
    MachineLayout layout;
    private SuspendedBatch suspended;
    private int profileStatus;
    private long menuVersion;
    List<Process> recipes;
    private List<Process> source = Catalog.processes();
    private String unavailable = "";
    final FluidBank tanks = new FluidBank(this);
    final NonNullList<ItemStack> inventory = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    final Mining mining;
    WorkshopControl dispatch;
    long waterBoostUntil = Long.MIN_VALUE;

    /** Persistent plant-specific data for drilling, pumping and mine controllers. */
    public final long[] aux = new long[8];

    private long lastTick = Long.MIN_VALUE;
    private long energy;
    private long seed;
    private boolean paused;
    private Process job;
    private Forecast estimate;
    private Settings active = new Settings(0, 0);
    private int heldActivity = ProcessMath.CATALYST_LIFE;
    private long heldCatalystKey;
    private long structureCheck = Long.MIN_VALUE;
    private int selection = -1, progress, ticks, status, heat, pressure;
    private int factor = 1;
    private boolean running;

    ProcessNode(BlockPos pos, BlockState state) {
        super(pos, state);
        frame = ((ProcessBlock) state.getBlock()).machine();
        mining = Mining.NAME.equals(frame) ? new Mining(this) : null;
        name = frame;
        if (WorkshopControl.device(name)) dispatch = new WorkshopControl(this);
        bindLayout(MachineLayout.of(name));
        recipes = recipesFor(name);
    }

    private void bindLayout(MachineLayout next) {
        layout = next;
        automation =
                IntStream.range(0, CATALYST + 1)
                        .filter(
                                i ->
                                        i < layout.inputItems()
                                                || i >= OUTPUT && i < OUTPUT + layout.outputItems()
                                                || i == CATALYST && layout.catalyst())
                        .toArray();
    }

    static List<Process> recipesFor(String name) {
        // A menu may arrive just before the client receives a complete reloaded rule snapshot.
        if (name.contains(":") && !Gameplay.current().machines().containsKey(name))
            return List.of();
        return ChemieraApi.forMachine(name);
    }

    /** Current explicit process selection, or an empty string in automatic mode. */
    public String selectedProcessId() {
        refreshRecipes();
        if (suspended != null) return suspended.choice();
        return !unavailable.isEmpty() ? unavailable : selected() == null ? "" : selected().id();
    }

    /** Selects an available recipe by stable ID. Call from a trusted server-side controller. */
    public boolean selectProcess(String id) {
        if (!(getLevel() instanceof ServerLevel server) || !server.getServer().isSameThread())
            return false;
        refreshRecipes();
        if (id == null || suspended != null) return false;
        if (id.isEmpty()) return control(1);
        var process = Catalog.process(id);
        return process != null && select(recipes.indexOf(process));
    }

    /** Native machine path, or the full ID of the configured profile. */
    public String machine() {
        return name;
    }

    /** Effective storage shape. A parked machine keeps its old lanes available for recovery. */
    public MachineLayout machineLayout() {
        refreshRecipes();
        return layout;
    }

    /** Reports a deleted configuration or a smaller replacement that would hide stored contents. */
    public boolean recoveringProfile() {
        refreshRecipes();
        return suspended != null;
    }

    boolean reserved() {
        return job != null || suspended != null && suspended.running();
    }

    long menuVersion() {
        refreshRecipes();
        return menuVersion;
    }

    /** Authorizes and programs an empty physical pool using the advanced circuit in hand. */
    public boolean configureMachine(ServerPlayer player, String target) {
        if (!MachineRules.FRAME.equals(frame)
                || target == null
                || !(level instanceof ServerLevel server)
                || !server.getServer().isSameThread()
                || !stillValid(player)
                || !player.mayBuild()
                || !server.mayInteract(player, worldPosition)
                || !MachineAccess.mayConfigure(this, player)
                || !player.getMainHandItem().is(Chemiera.item(MachineRules.PROGRAMMER)))
            return false;
        refreshRecipes();
        if (reserved() || !isEmpty() || target.equals(name)) return false;
        for (int i = 0; i < FluidBank.SIZE; i++) if (tanks.count(i) != 0) return false;
        if (!frame.equals(target) && !Gameplay.current().machines().containsKey(target))
            return false;
        name = target;
        bindLayout(MachineLayout.of(target));
        suspended = null;
        source = Catalog.processes();
        recipes = recipesFor(name);
        selection = -1;
        unavailable = "";
        cancel();
        heat = pressure = profileStatus = status = 0;
        factor = 1;
        structureCheck = Long.MIN_VALUE;
        profileChanged();
        return true;
    }

    private void profileChanged() {
        ++menuVersion;
        if (level instanceof ServerLevel) {
            invalidateMachinePorts();
            setChanged();
        }
    }

    private boolean fitsLayout(MachineLayout next) {
        if (reserved()
                && (layout.inputItems(tray()) > next.inputItems(tray())
                        || layout.outputItems(tray()) > next.outputItems(tray())
                        || layout.inputFluids(expanded()) > next.inputFluids(expanded())
                        || layout.outputFluids(expanded()) > next.outputFluids(expanded())
                        || layout.controls() && !next.controls()
                        || layout.catalyst() && !next.catalyst())) return false;
        if (!next.catalyst() && !getItem(CATALYST).isEmpty()
                || !next.tankUpgrade() && !getItem(TANK_UPGRADE).isEmpty()
                || !next.trayUpgrade() && !getItem(TRAY_UPGRADE).isEmpty()) return false;
        for (int n = 0; n < 6; ++n) {
            if (n >= next.inputItems(tray()) && !getItem(n).isEmpty()
                    || n >= next.outputItems(tray()) && !getItem(n + OUTPUT).isEmpty())
                return false;
        }
        for (int n = 0; n < 4; ++n) {
            if (n >= next.inputFluids(expanded()) && tanks.count(n) > 0
                    || n >= next.outputFluids(expanded()) && tanks.count(n + FluidBank.OUTPUT) > 0)
                return false;
        }
        return true;
    }

    // Never reinterpret a missing profile as an ordinary pool. Old inputs, output positions and
    // any in-flight operation stay parked until the active layout can represent them all.
    private boolean refreshProfile() {
        var rule = Gameplay.current().machines().get(name);
        var next = rule == null ? null : rule.layout();
        if (suspended == null && layout.equals(next)) return true;
        if (next == null || !fitsLayout(next)) {
            profileStatus = next == null ? PROFILE_REMOVED : PROFILE_CONFLICT;
            if (suspended == null) {
                suspended = SuspendedBatch.capture(this);
                recipes = List.of();
                job = null;
                estimate = null;
                running = false;
                selection = -1;
                profileChanged();
            }
            status = profileStatus;
            return false;
        }
        bindLayout(next);
        if (!next.controls()) heat = pressure = 0;
        if (suspended != null) {
            var prior = suspended;
            suspended = null;
            prior.restore(this);
        }
        profileStatus = 0;
        profileChanged();
        return true;
    }

    /** Key of a stored stack, or the empty string. */
    public String itemId(int slot) {
        var stack = getItem(slot);
        return stack.isEmpty() ? "" : LegacyMaterials.canonical(Chemiera.itemId(stack));
    }

    boolean expanded() {
        return FLUID_EXPANSION.equals(itemId(TANK_UPGRADE));
    }

    boolean tray() {
        return TRAY.equals(itemId(TRAY_UPGRADE));
    }

    boolean freeUpgrade(int slot) {
        if (suspended != null) return !reserved();
        if (slot == TANK_UPGRADE)
            return tanks.count(2) == 0
                    && tanks.count(3) == 0
                    && tanks.count(6) == 0
                    && tanks.count(7) == 0
                    && job == null;
        if (slot == TRAY_UPGRADE)
            return getItem(4).isEmpty()
                    && getItem(5).isEmpty()
                    && getItem(10).isEmpty()
                    && getItem(11).isEmpty()
                    && job == null;
        return true;
    }

    final Electronics fab = new Electronics();

    /** Prioritizes maximum yield for future batches. Never changes a running reservation. */
    public void preferYield(boolean enabled) {
        if (Electronics.wafer(name) && fab.conserve != enabled) {
            fab.conserve = enabled;
            setChanged();
        }
    }

    boolean ranRecently(long tick) {
        return status == Electronics.FILTERING && (lastTick == tick || lastTick == tick - 1);
    }

    void fabStatus(int code) {
        status = code;
        running = code == Electronics.FILTERING;
    }

    Process solderCandidate() {
        refreshRecipes();
        if (paused || !unavailable.isEmpty()) return null;
        for (var recipe : recipes) if (permitted(recipe) && match(recipe) == RUNNING) return recipe;
        return null;
    }

    Process selected() {
        return selection >= 0 && selection < recipes.size() ? recipes.get(selection) : null;
    }

    // Rebind by full process identity, never by a numeric position in a different table.
    private void refreshRecipes() {
        if (!name.equals(frame) && !refreshProfile()) return;
        var current = Catalog.processes();
        if (source == current) return;
        var prior = selected();
        var previous = job;
        source = current;
        recipes = recipesFor(name);
        var choice = prior == null ? null : Catalog.process(prior.id());
        selection = choice == null ? -1 : recipes.indexOf(choice);
        if (previous != null) {
            var candidate = Catalog.process(previous.id());
            if (candidate != null
                    && Catalog.executionKey(candidate) == Catalog.executionKey(previous)
                    && heldCatalystKey == CatalystRule.key(candidate.catalyst())
                    && recipes.contains(candidate)) job = candidate;
            else {
                cancel();
                unavailable = previous.id();
            }
        }
        if (prior != null && selection < 0 && unavailable.isEmpty()) unavailable = prior.id();
        if (!unavailable.isEmpty()) setChanged();
    }

    private boolean permitted(Process recipe) {
        if (!unavailable.isEmpty()) return false;
        if (job != null && job != recipe) return false;
        return job != null || selected() == null || selected() == recipe;
    }

    boolean validFluid(String id) {
        refreshRecipes();
        if (suspended != null) return false;
        if (name.equals(WorkshopUtilities.STATION)) return WorkshopUtilities.WATER.equals(id);
        if (name.equals(WorkshopUtilities.VALVE)) return Chemiera.fluid(id) != Fluids.EMPTY;
        if (name.equals("pumpjack")) return FieldRules.acceptsFluid(id);
        for (var recipe : recipes) {
            if (permitted(recipe))
                for (var input : recipe.fluidsIn()) {
                    if (input.id().equals(id)) return true;
                }
        }
        return false;
    }

    /** Source fluid in an inlet. */
    public String inputId(int tank) {
        return tanks.id(tank);
    }

    /** Amount in an inlet, measured in mB. */
    public int inputAmount(int tank) {
        return tanks.count(tank);
    }

    /** Consumes a known quantity from a plant process. */
    public void drainInput(int tank, int amount) {
        if (amount <= 0 || tank < 0 || tank >= layout.inputFluids() || inputAmount(tank) < amount)
            return;
        tanks.set(tank, inputId(tank), inputAmount(tank) - amount);
        setChanged();
    }

    /** Free space in a matching or unused outlet in mB. */
    public int outputRoom(String fullFluidId) {
        int i = tanks.outlet(fullFluidId);
        return i < 0 ? 0 : FluidBank.CAPACITY - tanks.count(i);
    }

    /** Adds a fully reserved volume to the appropriate plant outlet. */
    public void fillOutput(String fullFluidId, int amount) {
        if (amount <= 0 || outputRoom(fullFluidId) < amount) return;
        int i = tanks.outlet(fullFluidId);
        tanks.set(i, fullFluidId, tanks.count(i) + amount);
        setChanged();
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return inventory.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return inventory.get(slot);
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        inventory.set(slot, item);
        setChanged();
    }

    @Override
    public ItemStack removeItem(int slot, int n) {
        ItemStack stack = ContainerHelper.removeItem(inventory, slot, n);
        if (!stack.isEmpty()) setChanged();
        return stack;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(inventory, slot);
    }

    @Override
    public void clearContent() {
        inventory.clear();
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved()
                && level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5,
                                worldPosition.getZ() + 0.5)
                        <= 64;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack item) {
        refreshRecipes();
        if (item.isEmpty() || suspended != null) return false;
        String id = LegacyMaterials.canonical(Chemiera.itemId(item));
        if (slot == BATTERY) return FeItems.canDischarge(item);
        if (slot == TRAY_UPGRADE) return layout.trayUpgrade() && id.equals(TRAY);
        if (slot == TANK_UPGRADE) return layout.tankUpgrade() && id.equals(FLUID_EXPANSION);
        if (slot == CATALYST) {
            if (!layout.catalyst()) return false;
            for (var p : recipes) if (permitted(p) && p.catalyst().equals(id)) return true;
            return false;
        }
        if (slot < 0 || slot >= layout.inputItems(tray())) return false;
        if (mining != null) return Mining.accepts(slot, id);
        if (name.equals("drilling_rig"))
            return id.equals("mhera:mining_pipe") || id.equals("chera:drilling_mud");
        if (name.equals("pumpjack")) return FieldRules.acceptsItem(id);
        for (var p : recipes) {
            if (permitted(p)) for (var part : p.itemsIn()) if (part.id().equals(id)) return true;
        }
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        refreshRecipes();
        return automation;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (mining != null && slot != 0) return false;
        return (slot < OUTPUT || slot == CATALYST)
                && canPlaceItem(slot, stack)
                && MachineAccess.permits(this, side, MachineAccess.Channel.ITEM, true);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (recoveringProfile()) return false;
        if (!MachineAccess.permits(this, side, MachineAccess.Channel.ITEM, false)) return false;
        if (slot == CATALYST) return CatalystRule.isSpent(itemId(slot));
        return slot >= OUTPUT && slot < OUTPUT + layout.outputItems(tray());
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        if (mining != null && slot > 0 && slot < OUTPUT) return 1;
        return slot >= CATALYST ? 1 : stack.getMaxStackSize();
    }

    @Override
    public long feStored() {
        return energy;
    }

    @Override
    public long feCapacity() {
        return CAPACITY;
    }

    @Override
    public long maxReceive() {
        return 65_536;
    }

    @Override
    public long maxExtract() {
        return name.equals(WorkshopUtilities.CABINET) ? DispatchMath.MAX_POWER : 0;
    }

    @Override
    public long faceLimit(Direction side, boolean input) {
        if (!input && name.equals(WorkshopUtilities.CABINET))
            return dispatch.utilities.allowance(side);
        return Long.MAX_VALUE;
    }

    @Override
    public double offer() {
        return name.equals(WorkshopUtilities.CABINET) ? dispatch.utilities.offer() : 0;
    }

    @Override
    public double draw(double requested) {
        return name.equals(WorkshopUtilities.CABINET) ? dispatch.utilities.draw(requested) : 0;
    }

    @Override
    public double receive(double amount) {
        if (!Double.isFinite(amount) || amount < 1 || isRemoved()) return 0;
        long accepted = Math.min(CAPACITY - energy, (long) amount);
        if (accepted > 0) {
            energy += accepted;
            setChanged();
        }
        return accepted;
    }

    /** Charges work only when there is sufficient energy for this whole operation. */
    public boolean spend(int fe) {
        if (fe < 0 || energy < fe) return false;
        if (fe > 0) {
            energy -= fe;
            setChanged();
        }
        return true;
    }

    @Override
    public boolean ranThisTick(ServerLevel server) {
        return lastTick == server.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return name.equals(WorkshopUtilities.CABINET) ? WorkshopUtilities.CABINET_PORTS : PORTS;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) WorldEnergy.connect(this);
    }

    @Override
    public void onChunkUnloaded() {
        WorldEnergy.disconnect(this);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        WorldEnergy.disconnect(this);
        super.setRemoved();
    }

    @Override
    public List<FluidContents> fluidContents() {
        var contents = new ArrayList<FluidContents>();
        for (int slot = 0; slot < tanks.size(); ++slot) {
            int i = tanks.lane(slot);
            if (tanks.capacity(i) > 0 && tanks.count(i) > 0) {
                contents.add(
                        new FluidContents(
                                ProcessMenu.fluidName(tanks.id(i)),
                                tanks.count(i),
                                tanks.capacity(i)));
            }
        }
        return contents;
    }

    @Override
    public boolean exchangeHeldFluid(Player player, InteractionHand hand, Direction side) {
        return tanks.size() > 0
                && MachineAccess.connects(this, side)
                && MachineFluids.exchange(this, player, hand, side);
    }

    @Override
    public Component getDisplayName() {
        return MachineRules.title(name);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        refreshRecipes();
        return new ProcessMenu(id, inventory, name, this);
    }

    /** Open the local controller, subject to the same use permissions as its front panel. */
    public void open(ServerPlayer player) {
        refreshRecipes();
        if (stillValid(player) && MachineAccess.mayConfigure(this, player))
            Machines.show(this, player);
    }

    /** Reports a field operation's meter and translated oil status code. */
    public void display(int progress, int duration, String suffix, boolean active) {
        this.progress = progress;
        this.ticks = duration;
        running = active;
        status = active ? RUNNING : IDLE;
        if (suffix != null && !suffix.isEmpty()) {
            for (int i = 1; i < Plant.STATUS.length; ++i)
                if (suffix.equals(Plant.STATUS[i])) {
                    status = OIL + i;
                    break;
                }
        }
    }

    void tickMachine(ServerLevel server, BlockState state) {
        refreshRecipes();
        boolean poll = running || lastTick == Long.MIN_VALUE;
        lastTick = server.getGameTime();
        var cell = getItem(BATTERY);
        if (suspended == null && !cell.isEmpty() && energy < CAPACITY)
            FeTransfer.discharge(this, cell, maxReceive());
        if (lastTick >= structureCheck || lastTick + 20 < structureCheck) {
            factor = Math.max(0, Math.min(64, Plant.factor(this, server)));
            structureCheck = lastTick + 20;
        }
        running = false;
        if (suspended != null) status = profileStatus;
        else if (!unavailable.isEmpty()) status = UNAVAILABLE;
        else if (paused) status = PAUSED;
        else if (name.equals(Electronics.ROOM)) fab.filter(this, server);
        else if (WorkshopControl.device(name)) dispatch.tick(server);
        else if (mining != null) mining.tick(server);
        else if (MachineLayout.FIELD_EQUIPMENT.contains(name)) {
            if (!Plant.tick(this, server)) status = IDLE;
        } else if (factor < 1) status = INCOMPLETE;
        else if (dispatch != null && job == null && !dispatch.authorized(server)) status = MANAGED;
        else if (poll || job != null || (lastTick + worldPosition.asLong()) % 5 == 0) run(server);
        if (!isRemoved()) {
            int phase = (int) ((lastTick / 6) & 3);
            int stroke = name.equals("pumpjack") && running ? (phase == 3 ? 1 : phase) : 1;
            if (state.getValue(ProcessBlock.ACTIVE) != running
                    || state.getValue(ProcessBlock.STROKE) != stroke) {
                server.setBlock(
                        worldPosition,
                        state.setValue(ProcessBlock.ACTIVE, running)
                                .setValue(ProcessBlock.STROKE, stroke),
                        2);
            }
        }
        if (running && (lastTick + worldPosition.asLong()) % 58 == 0) {
            var sound =
                    switch (name) {
                        case "pyrolyzer", "molten_electrolyzer" -> SoundEvents.FURNACE_FIRE_CRACKLE;
                        case "crystallizer",
                                "filter",
                                "dissolver",
                                "catalytic_pool",
                                "vacuum_still" ->
                                SoundEvents.BREWING_STAND_BREW;
                        default -> SoundEvents.PISTON_EXTEND;
                    };
            server.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.18f, 0.7f);
        }
    }

    private boolean hasItems(Process p) {
        for (Part need : p.itemsIn()) {
            int due = need.amount();
            for (int i = 0; i < layout.inputItems(tray()) && due > 0; i++) {
                if (itemId(i).equals(need.id())) due -= getItem(i).getCount();
            }
            if (due > 0) return false;
        }
        return true;
    }

    private boolean fitsItems(List<Part> results, List<ItemStack> out) {
        for (Part part : results) {
            int n = part.maximumAmount();
            var sample = Chemiera.stack(part.id(), 1);
            if (sample.isEmpty()) return false;
            for (int i = 0; i < out.size() && n > 0; ++i) {
                ItemStack here = out.get(i);
                if (here.isEmpty() || !MachineHost.same(here, sample)) continue;
                int add = Math.min(n, here.getMaxStackSize() - here.getCount());
                here.grow(add);
                n -= add;
            }
            for (int i = 0; i < out.size() && n > 0; ++i) {
                if (!out.get(i).isEmpty()) continue;
                int add = Math.min(n, sample.getMaxStackSize());
                var result = sample.copy();
                result.setCount(add);
                out.set(i, result);
                n -= add;
            }
            if (n > 0) return false;
        }
        return true;
    }

    private List<ItemStack> outputCopy() {
        List<ItemStack> copy = new ArrayList<>();
        for (int i = 0; i < layout.outputItems(tray()); ++i) copy.add(getItem(OUTPUT + i).copy());
        return copy;
    }

    private int match(Process p) {
        if (p.fluidsIn().size() > layout.inputFluids(expanded())
                || p.fluidsOut().size() > layout.outputFluids(expanded())) return NEED_TANK;
        if (!tray() && com.chemiera.chera.ProcessData.needsTray(p)) return NEED_TRAY;
        if (!hasItems(p) || !tanks.enough(p.fluidsIn())) return NEED_INPUT;
        if (!p.catalyst().isEmpty()) {
            String cat = itemId(CATALYST);
            if (CatalystRule.isSpent(cat)) return EXHAUSTED;
            if (getItem(CATALYST).getCount() != 1) return NEED_CATALYST;
            if (!p.catalyst().equals(cat)) return NEED_CATALYST;
        }
        return RUNNING;
    }

    private int activity() {
        String id = itemId(CATALYST);
        CatalystRule rule = CatalystRule.find(id);
        return rule != null
                ? rule.activity(used(getItem(CATALYST)))
                : CatalystRule.isSpent(id) ? 0 : ProcessMath.CATALYST_LIFE;
    }

    private boolean hasFeed() {
        for (int i = 0; i < layout.inputItems(); i++) if (!getItem(i).isEmpty()) return true;
        for (int i = 0; i < layout.inputFluids(); i++) if (tanks.count(i) > 0) return true;
        return false;
    }

    private void run(ServerLevel server) {
        if (job == null) {
            // A pack may lower the life below the wear already stored on an inserted item.
            var inserted = getItem(CATALYST);
            if (inserted.getCount() == 1) {
                var rule = CatalystRule.find(itemId(CATALYST));
                if (rule != null && used(inserted) >= rule.life()) {
                    inventory.set(CATALYST, Chemiera.stack(rule.spent(), 1));
                    status = EXHAUSTED;
                    setChanged();
                    return;
                }
            }
            Process candidate = selected();
            if (candidate == null) {
                status = IDLE;
                if (!hasFeed()) return;
                for (var option : recipes) {
                    int s = match(option);
                    if (s == RUNNING) {
                        s = fab.permit(option, server);
                        if (s != RUNNING) status = s;
                    }
                    if (s == RUNNING) {
                        candidate = option;
                        break;
                    }
                    if (s == EXHAUSTED || s == NEED_CATALYST) status = s;
                    else if ((s == NEED_TANK || s == NEED_TRAY)
                            && hasItems(option)
                            && tanks.enough(option.fluidsIn())) status = s;
                }
                if (candidate == null) return;
            }
            status = match(candidate);
            if (status == RUNNING) status = fab.permit(candidate, server);
            if (status != RUNNING) return;
            Settings point = new Settings(heat, pressure);
            int remaining =
                    CatalystRule.find(candidate.catalyst()) != null
                            ? activity()
                            : ProcessMath.CATALYST_LIFE;
            Forecast work = ProcessMath.forecast(candidate, point, remaining);
            int grade = Electronics.wafer(name) ? fab.count(server) : 0;
            if (grade > 0) work = Fabrication.forecast(work, grade);
            if (!tanks.fits(work.fluids()) || !fitsItems(work.items(), outputCopy())) {
                status = NO_ROOM;
                return;
            }
            if (energy < work.fe()) {
                status = NO_ENERGY;
                return;
            }
            fab.start(candidate, grade);
            job = candidate;
            active = point;
            heldActivity = remaining;
            heldCatalystKey = CatalystRule.key(candidate.catalyst());
            estimate = work;
            ticks = estimate.ticks();
            progress = 0;
            seed = server.getRandom().nextLong();
            setChanged();
        }
        status = match(job);
        if (status == RUNNING && Electronics.wafer(name)) status = fab.permit(job, server);
        if (status != RUNNING) return;
        // Native automation cannot insert into outputs; reserve space again at commit
        // in case the world was saved and later loaded with different stack limits.
        // Utility cooling increases throughput. The extra work still pays normal FE.
        int bonus = lastTick < waterBoostUntil && lastTick % 4 == 0 ? 1 : 0;
        int step = Math.min(factor + bonus, ticks - progress);
        if (step <= 0) {
            cancel();
            return;
        }
        if (estimate.fe() > 0) step = (int) Math.min(step, energy / estimate.fe());
        if (step <= 0) {
            status = NO_ENERGY;
            return;
        }
        if (progress + step >= ticks
                && (!tanks.fits(estimate.fluids()) || !fitsItems(estimate.items(), outputCopy()))) {
            status = NO_ROOM;
            return;
        }
        if (!spend(step * estimate.fe())) {
            status = NO_ENERGY;
            return;
        }
        progress += step;
        running = true;
        setChanged();
        if (progress >= ticks) finish();
    }

    private void finish() {
        var random = new Random(seed);
        List<Part> rolled = ProcessMath.resolveItems(estimate, random);
        List<ItemStack> out = outputCopy();
        if (!fitsItems(rolled, out))
            throw new IllegalStateException("Lost Chemiera output reservation");
        for (var part : job.itemsIn()) {
            int due = part.amount();
            for (int i = 0; i < layout.inputItems(tray()) && due > 0; ++i) {
                if (part.id().equals(itemId(i))) {
                    int n = Math.min(due, getItem(i).getCount());
                    getItem(i).shrink(n);
                    due -= n;
                }
            }
        }
        for (var p : job.fluidsIn()) drainInput(tanks.inlet(p.id()), p.amount());
        for (var p : estimate.fluids()) {
            if (p.chance() >= 10000 || random.nextInt(10000) < p.chance())
                fillOutput(p.id(), p.amount());
        }
        for (int i = 0; i < out.size(); i++) inventory.set(OUTPUT + i, out.get(i));
        if (dispatch != null) dispatch.finished(job, rolled, estimate.fluids());
        fab.finish(job);
        var catalyst = CatalystRule.find(job.catalyst());
        if (catalyst != null) {
            int n = catalyst.afterBatch(used(getItem(CATALYST)), job, active);
            if (n >= catalyst.life()) {
                inventory.set(CATALYST, Chemiera.stack(catalyst.spent(), 1));
            } else {
                mark(getItem(CATALYST), n);
            }
        }
        cancel();
    }

    private void cancel() {
        fab.cancel();
        job = null;
        estimate = null;
        progress = 0;
        ticks = 0;
        seed = 0;
        setChanged();
    }

    boolean locked(int slot) {
        if (slot == TANK_UPGRADE || slot == TRAY_UPGRADE) return !freeUpgrade(slot);
        return reserved() && (slot < OUTPUT || slot == CATALYST);
    }

    boolean select(int index) {
        if (index < 0 || index >= recipes.size()) return false;
        unavailable = "";
        selection = index;
        setChanged();
        return true;
    }

    boolean control(int button) {
        if (mining != null && button != 0) return mining.control(button);
        if (suspended != null && button != 0 && button != 6) return false;
        switch (button) {
            case 0 -> paused = !paused;
            case 14 -> {
                if (!Electronics.wafer(name)) return false;
                preferYield(!fab.conserve);
            }
            case 1 -> {
                selection = -1;
                unavailable = "";
            }
            case 2, 3, 7, 8 -> {
                if (recipes.isEmpty()) return false;
                int shift =
                        (button == 2 || button == 7 ? -1 : 1)
                                * (button > 6 && recipes.size() > 10 ? 10 : 1);
                int from = selection >= 0 ? selection : (shift < 0 ? 0 : -1);
                unavailable = "";
                selection = Math.floorMod(from + shift, recipes.size());
            }
            case 4 -> {
                if (!layout.controls()) return false;
                heat = (heat + 1) % 4;
            }
            case 5 -> {
                if (!layout.controls()) return false;
                pressure = (pressure + 1) % 4;
            }
            case 6 -> {
                if (!paused) return false;
                if (suspended != null) suspended = new SuspendedBatch();
                cancel();
            }
            default -> {
                return false;
            }
        }
        setChanged();
        return true;
    }

    int value(int i) {
        if (WorkshopControl.device(name) && WorkshopControl.panelField(i)) return dispatch.value(i);
        if (mining != null && i >= 18 && i < 26) return mining.value(i);
        return switch (i) {
            case 0 -> (int) (energy & 65535);
            case 1 -> (int) (energy >>> 16);
            case 2 -> progress & 65535;
            case 3 -> progress >>> 16;
            case 4 -> ticks & 65535;
            case 5 -> ticks >>> 16;
            case 6 -> selection + 1;
            case 7 -> job == null ? 0 : recipes.indexOf(job) + 1;
            case 8 -> status;
            case 9 -> heat;
            case 10 -> pressure;
            case 11 -> activity();
            case 12 -> factor;
            case 13 -> paused ? 1 : 0;
            case 14 -> active.heat();
            case 15 -> active.pressure();
            case 16 -> heldActivity;
            case 17 -> (freeUpgrade(TANK_UPGRADE) ? 0 : 1) | (freeUpgrade(TRAY_UPGRADE) ? 0 : 2);
            case 34 -> reserved() ? 1 : 0;
            case 35, 36 -> fab.value(this, i);
            case 37 -> fab.conserve ? 1 : 0;
            default -> {
                int n = (i - 18) / 2;
                yield i % 2 == 0 ? Machines.fluidIndex(tanks.id(n)) : tanks.count(n);
            }
        };
    }

    void write(ObjLongConsumer<String> number, BiConsumer<String, String> text) {
        if (dispatch != null) dispatch.save(number, text);
        if (mining != null) mining.save(text);
        if (!name.equals(frame)) {
            text.accept("MachineProfile", name);
            number.accept("MachineLayout", layout.packed());
        }
        number.accept("Power", energy);
        number.accept("Pause", paused ? 1 : 0);
        number.accept("Heat", heat);
        number.accept("Pressure", pressure);
        if (suspended == null) writeBatch(number, text);
        else suspended.write(number, text);
        for (int i = 0; i < FluidBank.SIZE; ++i) {
            text.accept("Fluid" + i, tanks.id(i));
            number.accept("Amount" + i, tanks.count(i));
            number.accept("Plant" + i, aux[i]);
        }
    }

    void writeBatch(ObjLongConsumer<String> number, BiConsumer<String, String> text) {
        fab.save(number);
        text.accept(
                "Choice",
                !unavailable.isEmpty() ? unavailable : selected() == null ? "" : selected().id());
        if (!unavailable.isEmpty()) text.accept("HeldProcess", unavailable);
        if (job != null) {
            text.accept("Operation", job.id());
            number.accept("OperationKey", Catalog.executionKey(job));
            number.accept("Progress", progress);
            number.accept("Seed", seed);
            number.accept("BatchHeat", active.heat());
            number.accept("BatchPressure", active.pressure());
            number.accept("Activity", heldActivity);
            number.accept("CatalystKey", heldCatalystKey);
        }
    }

    private static int clamp(long n, int limit) {
        return (int) Math.max(0, Math.min(n, limit));
    }

    void read(ToLongFunction<String> number, Function<String, String> text) {
        dispatch = WorkshopControl.load(this, number, text);
        if (mining != null) mining.load(text);
        energy = clamp(number.applyAsLong("Power"), CAPACITY);
        paused = number.applyAsLong("Pause") != 0;
        heat = clamp(number.applyAsLong("Heat"), 3);
        pressure = clamp(number.applyAsLong("Pressure"), 3);
        readTanks(number, text);
        String saved = text.apply("MachineProfile");
        if (MachineRules.FRAME.equals(frame) && saved != null && !saved.isEmpty()) {
            name =
                    saved.length() <= 160 && saved.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                            ? saved
                            : "chera:missing_profile";
            try {
                bindLayout(MachineLayout.unpack((int) number.applyAsLong("MachineLayout")));
            } catch (IllegalArgumentException badLayout) {
                // Show the full physical inventory if the saved shape is missing or malformed.
                bindLayout(new MachineLayout(6, 4, 6, 4, true, true, true));
            }
            suspended = SuspendedBatch.load(number, text);
            recipes = List.of();
            selection = -1;
            job = null;
            estimate = null;
            running = false;
            ticks = 0;
            progress = suspended.progress();
            refreshProfile();
        } else {
            name = frame;
            suspended = null;
            profileStatus = 0;
            bindLayout(MachineLayout.of(frame));
            readBatch(number, text);
        }
    }

    void readBatch(ToLongFunction<String> number, Function<String, String> text) {
        fab.read(number);
        source = Catalog.processes();
        recipes = recipesFor(name);
        String choiceKey = java.util.Objects.requireNonNullElse(text.apply("Choice"), "");
        var choice = Catalog.process(choiceKey);
        selection = choice == null ? -1 : recipes.indexOf(choice);
        String operation = java.util.Objects.requireNonNullElse(text.apply("Operation"), "");
        var candidate = Catalog.process(operation);
        job = candidate != null && recipes.contains(candidate) ? candidate : null;
        unavailable =
                job == null && !operation.isEmpty() ? operation : selection < 0 ? choiceKey : "";
        String held = text.apply("HeldProcess");
        if (held != null && !held.isEmpty()) unavailable = held;
        if (job != null) {
            long stored = number.applyAsLong("OperationKey");
            var original = Catalog.builtin(operation);
            if (stored == 0 && original != null) stored = Catalog.executionKey(original);
            heldCatalystKey = number.applyAsLong("CatalystKey");
            if (stored != Catalog.executionKey(job)
                    || heldCatalystKey != CatalystRule.key(job.catalyst())) {
                unavailable = operation;
                job = null;
            }
        }
        estimate = null;
        ticks = progress = 0;
        running = false;
        status = unavailable.isEmpty() ? IDLE : UNAVAILABLE;
        if (job != null) {
            seed = number.applyAsLong("Seed");
            active =
                    new Settings(
                            clamp(number.applyAsLong("BatchHeat"), 3),
                            clamp(number.applyAsLong("BatchPressure"), 3));
            heldActivity = clamp(number.applyAsLong("Activity"), ProcessMath.CATALYST_LIFE);
            estimate = fab.restore(ProcessMath.forecast(job, active, heldActivity));
            ticks = estimate.ticks();
            progress = clamp(number.applyAsLong("Progress"), ticks - 1);
        }
    }

    private void readTanks(ToLongFunction<String> number, Function<String, String> text) {
        for (int i = 0; i < FluidBank.SIZE; ++i) {
            aux[i] = number.applyAsLong("Plant" + i);
            String fluid = LegacyMaterials.canonical(text.apply("Fluid" + i));
            if (!fluid.isEmpty()
                    && fluid.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    && Chemiera.fluid(fluid) != null
                    && Chemiera.fluid(fluid) != Fluids.EMPTY) {
                tanks.set(i, fluid, clamp(number.applyAsLong("Amount" + i), FluidBank.CAPACITY));
            } else tanks.set(i, "", 0);
        }
    }
}
