package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.VehicleRule;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.power.FeItems;
import java.util.function.BiConsumer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Shared, server-authoritative drivetrain, cargo and operator interlocks. */
abstract class RigBase extends Entity {
    static final int CARGO_SIZE = 27;
    private static final EntityDataAccessor<Integer> STATUS =
            SynchedEntityData.defineId(RigBase.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AIM =
            SynchedEntityData.defineId(RigBase.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRAVEL =
            SynchedEntityData.defineId(RigBase.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STROKE =
            SynchedEntityData.defineId(RigBase.class, EntityDataSerializers.INT);
    final Plant kind;
    final Level scene;
    final Powertrain motor = new Powertrain();
    final Driver input = new Driver();
    final SimpleContainer hold =
            new SimpleContainer(CARGO_SIZE) {
                @Override
                public boolean stillValid(Player player) {
                    return RigBase.this.isAlive()
                            && RigBase.this.distanceToSqr(player) < 64
                            && !player.isSpectator()
                            && (getFirstPassenger() == null || getFirstPassenger() == player)
                            && scene.mayInteract(player, blockPosition());
                }
            };
    boolean assist, auxiliary;
    int offset;
    int grade;
    private int delay, previousStroke, currentStroke, previousTravel, currentTravel;
    private float previousArm, currentArm;
    private double speed;
    private String fault = "";
    private int nextHud;
    private float lockedHeading;
    private boolean headingKnown;
    private int poweredTicks;

    RigBase(EntityType<?> type, Level level, Plant plant) {
        super(type, level);
        kind = plant;
        scene = level;
    }

    final VehicleRule rule() {
        return Gameplay.current().vehicles().get(kind.id());
    }

    static void data(BiConsumer<EntityDataAccessor<Integer>, Integer> define) {
        define.accept(STATUS, 0);
        define.accept(AIM, 0);
        define.accept(TRAVEL, 0);
        define.accept(STROKE, 0);
    }

    abstract void clientStep();

    abstract void tell(ServerPlayer player, Component text);

    abstract boolean grounded();

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity rider) {
        return rider instanceof Player && !isVehicle();
    }

    @Override
    protected void removePassenger(Entity rider) {
        super.removePassenger(rider);
        halt();
    }

    final void halt() {
        input.clear();
        delay = 0;
        speed = 0;
        fault = "";
        headingKnown = false;
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (!scene.isClientSide()) sync(false);
    }

    /** Validates a driver's held keys and single presses on the server thread. */
    public static void receive(ServerPlayer player, int eid, int flags) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (player.getVehicle() instanceof RigBase machine
                && machine.getId() == eid
                && machine.isAlive()
                && machine.getFirstPassenger() == player) {
            machine.input.accept(player.getUUID(), machine.tickCount, flags);
        }
    }

    private void openHold(ServerPlayer pilot) {
        if (!hold.stillValid(pilot)) return;
        pilot.openMenu(
                new SimpleMenuProvider(
                        (id, inv, user) -> ChestMenu.threeRows(id, inv, hold),
                        Component.translatable("entity.chera." + kind.path)));
    }

    private void feedback(ServerPlayer player, String id, Object... values) {
        tell(player, Component.translatable("vehicle.chera." + id, values));
    }

    private void exchange(ServerPlayer player, InteractionHand hand, ItemStack replacement) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getCount() == 1) player.setItemInHand(hand, replacement);
        else {
            stack.shrink(1);
            if (!player.addItem(replacement)) player.drop(replacement, false);
        }
    }

    private boolean service(ServerPlayer player, InteractionHand hand) {
        var held = player.getItemInHand(hand);
        if (held.isEmpty()) return false;
        var rule = rule();
        if (held.is(Chemiera.item("drive_conversion_kit"))) {
            if (rule == null || !rule.electric()) {
                feedback(player, "fault.disabled");
                return true;
            }
            if (motor.electric()) feedback(player, "already_electric");
            else if (!motor.convert()) feedback(player, "recover");
            else {
                if (!player.isCreative()) held.shrink(1);
                feedback(player, "converted");
                sync(false);
            }
            return true;
        }
        if (motor.electric()) {
            if (rule == null || !rule.electric()) return false;
            if (FeItems.canDischarge(held) && held.getCount() == 1) {
                motor.charge(FeItems.discharge(held, motor.chargeRoom()));
                feedback(player, "charged", motor.remaining());
                return true;
            }
            return false;
        }
        var grade = motor.fuel();
        if (held.is(Items.BUCKET)) {
            if (motor.recover(1000))
                exchange(player, hand, new ItemStack(Chemiera.item(grade.name + "_bucket")));
            else feedback(player, "recover");
            return true;
        }
        if (CellPlatform.isCell(held)) {
            var content = CellPlatform.contents(held);
            if (content.amount() == 0) {
                int amount = Math.min(1000, motor.remaining());
                String fluid = "chera:" + grade.name;
                if (amount == 0 || !CellPlatform.admits(held, fluid)) {
                    feedback(player, "wrong_cell");
                    return true;
                }
                var filled = CellPlatform.withContents(held, fluid, amount);
                var filledData = CellPlatform.contents(filled);
                if (amount == filledData.amount()
                        && fluid.equals(filledData.id())
                        && motor.recover(amount)) {
                    exchange(player, hand, filled);
                    feedback(player, "fueled", motor.remaining());
                } else feedback(player, "wrong_cell");
                return true;
            }
            if (rule == null || !rule.combustion()) return false;
            for (var fuel : Powertrain.Fuel.values()) {
                if (!("chera:" + fuel.name).equals(content.id())) continue;
                var shell = CellPlatform.withContents(held, "", 0);
                if (!shell.isEmpty()
                        && !CellPlatform.containsFluid(shell)
                        && motor.refuel(fuel, content.amount())) {
                    exchange(player, hand, shell);
                    feedback(player, "fueled", motor.remaining());
                } else feedback(player, "cannot_fill");
                return true;
            }
            feedback(player, "wrong_cell");
            return true;
        }
        if (rule == null || !rule.combustion()) return false;
        for (var fuel : Powertrain.Fuel.values()) {
            if (!held.is(Chemiera.item(fuel.name + "_bucket"))) continue;
            if (motor.refuel(fuel, 1000)) {
                exchange(player, hand, new ItemStack(Items.BUCKET));
                feedback(player, "fueled", motor.remaining());
            } else feedback(player, "cannot_fill");
            return true;
        }
        return false;
    }

    final InteractionResult board(Player player, InteractionHand hand) {
        if (!isAlive() || player.isSpectator()) return InteractionResult.PASS;
        if (scene.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer pilot)
                || isVehicle()
                || !scene.mayInteract(player, blockPosition())) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) openHold(pilot);
        else if (!service(pilot, hand)) {
            var rule = rule();
            if (rule == null || !rule.powered(motor.electric())) {
                feedback(pilot, "fault.disabled");
                return InteractionResult.FAIL;
            }
            if (player.startRiding(this)) {
                input.clear();
                grade = (int) Math.floor(getY() + .1);
                nextHud = tickCount + 40;
                feedback(
                        pilot,
                        "controls",
                        Component.keybind("key.chera.vehicle.work"),
                        Component.keybind("key.chera.vehicle.assist"),
                        Component.keybind("key.chera.vehicle.mode"),
                        Component.keybind("key.chera.vehicle.hold"));
            } else return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    /** Crouch-attack an empty parked machine to recover it. Cargo must be unloaded first. */
    final boolean dismantle(DamageSource src) {
        if (!(src.getEntity() instanceof ServerPlayer pilot)
                || !pilot.isShiftKeyDown()
                || src.getDirectEntity() != pilot
                || isVehicle()
                || !isAlive()
                || !pilot.mayBuild()
                || !scene.mayInteract(pilot, blockPosition())
                || !(scene instanceof ServerLevel world)) return false;
        if (!hold.isEmpty()) {
            feedback(pilot, "unload");
            return false;
        }
        if (!motor.electric() && motor.remaining() > 0) {
            feedback(pilot, "recover");
            return false;
        }
        var item = new ItemStack(Chemiera.item(kind.path));
        var dropped = new ItemEntity(world, getX(), getY() + .4, getZ(), item);
        if (!world.addFreshEntity(dropped)) return false;
        if (motor.electric()) {
            var kit = new ItemStack(Chemiera.item("drive_conversion_kit"));
            if (!pilot.addItem(kit)) pilot.drop(kit, false);
        }
        discard();
        return true;
    }

    final NonNullList<ItemStack> cargoList() {
        var copy = NonNullList.withSize(CARGO_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < CARGO_SIZE; i++) copy.set(i, hold.getItem(i));
        return copy;
    }

    final void restoreCargo(java.util.List<ItemStack> items) {
        hold.clearContent();
        for (int i = 0; i < Math.min(items.size(), CARGO_SIZE); i++) hold.setItem(i, items.get(i));
    }

    final int[] saveMeter() {
        return new int[] {
            motor.electric() ? 1 : 0,
            motor.fuel().ordinal(),
            motor.remaining(),
            motor.residual(),
            assist ? 1 : 0,
            auxiliary ? 1 : 0,
            offset
        };
    }

    final void restoreMeter(int[] state) {
        if (state.length < 7) return;
        motor.restore(state[0] == 1, state[1], state[2], state[3]);
        assist = state[4] == 1;
        auxiliary = state[5] == 1;
        offset = Math.max(-2, Math.min(2, state[6]));
        grade = (int) Math.floor(getY() + .1);
        halt();
    }

    private void recharge() {
        if (!motor.electric() || motor.chargeRoom() == 0) return;
        for (int i = 0; i < hold.getContainerSize(); i++) {
            var cell = hold.getItem(i);
            if (cell.getCount() != 1 || !FeItems.canDischarge(cell)) continue;
            long accepted = FeItems.discharge(cell, Math.min(8192, motor.chargeRoom()));
            if (accepted <= 0) continue;
            motor.charge(accepted);
            hold.setChanged();
            break;
        }
    }

    final void brake(String reason) {
        speed = 0;
        input.brake();
        fault = reason;
        nextHud = 0;
    }

    private void toggle(int keys, VehicleRule rule) {
        if (!rule.assist()) assist = false;
        if (!rule.auxiliary()) auxiliary = false;
        if (rule.assist() && (keys & Driver.ASSIST) != 0) {
            assist = !assist;
            headingKnown = false;
            grade = (int) Math.floor(getY() + .1);
        }
        if (rule.auxiliary() && (keys & Driver.AUX) != 0) auxiliary = !auxiliary;
        int dir = Driver.axis(keys, Driver.RAISE, Driver.LOWER);
        offset = Math.min(2, Math.max(-2, offset + dir));
        if ((keys & Driver.EDGES) != 0) {
            nextHud = 0;
            fault = "";
        }
    }

    private void instrument(ServerPlayer pilot) {
        if (tickCount < nextHud) return;
        nextHud = tickCount + 8;
        if (input.blocked() && !fault.isEmpty()) {
            feedback(pilot, "fault." + fault);
            return;
        }
        int used = 0;
        for (int i = 0; i < CARGO_SIZE; i++) if (!hold.getItem(i).isEmpty()) used++;
        var mode =
                Component.translatable(
                        "vehicle.chera.mode." + kind.path + "." + (auxiliary ? "1" : "0"));
        var steer = Component.translatable("vehicle.chera." + (assist ? "assist" : "manual"));
        String meter = motor.remaining() + (motor.electric() ? " FE" : " mB");
        feedback(pilot, "gauges", meter, used, mode, steer, (offset > 0 ? "+" : "") + offset);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(scene instanceof ServerLevel world)) {
            clientStep();
            previousTravel = currentTravel;
            previousStroke = currentStroke;
            previousArm = currentArm;
            currentTravel = entityData.get(TRAVEL);
            currentStroke = entityData.get(STROKE);
            currentArm = entityData.get(AIM) * .01f;
            return;
        }
        var rule = rule();
        if (rule != null && rule.electric() && tickCount % 3 == 0) recharge();
        if (delay > 0) delay--;
        if (!(getFirstPassenger() instanceof ServerPlayer pilot)
                || !pilot.isAlive()
                || pilot.isSpectator()) {
            halt();
            advance(world, null, 0, rule);
            return;
        }
        int keys = input.poll(pilot.getUUID(), tickCount);
        if ((keys & Driver.HOLD) != 0) {
            halt();
            openHold(pilot);
            return;
        }
        if (pilot.containerMenu != pilot.inventoryMenu) {
            halt();
            return;
        }
        if (rule == null || !rule.powered(motor.electric())) {
            halt();
            if (tickCount >= nextHud) {
                feedback(pilot, "fault.disabled");
                nextHud = tickCount + 40;
            }
            advance(world, null, 0, rule);
            return;
        }
        toggle(keys, rule);
        int turnCost = rule.cost(rule.turnFe(), motor.electric());
        int workCost = rule.cost(rule.workFe(), motor.electric());
        if (!headingKnown) {
            lockedHeading = Driver.cardinal(getYRot());
            headingKnown = true;
        }
        int turn = Driver.axis(keys, Driver.RIGHT, Driver.LEFT);
        int thrust = Driver.axis(keys, Driver.FORWARD, Driver.BACK);
        boolean work = (keys & Driver.WORK) != 0;
        if (kind == Plant.DIGGER) {
            float angle = net.minecraft.util.Mth.wrapDegrees(pilot.getYRot() - getYRot());
            if (assist) angle = Math.round(angle / 15f) * 15f;
            entityData.set(AIM, Math.round(angle * 100));
        }
        if (assist && kind != Plant.DIGGER && turn == 0) {
            setYRot(lockedHeading);
        } else if (turn != 0 && motor.enough(turnCost)) {
            setYRot(getYRot() + turn * (kind == Plant.BORER ? 1.5f : 3.5f));
            lockedHeading = Driver.cardinal(getYRot());
            motor.spend(turnCost);
        }
        boolean busy = false;
        if (work && grounded()) {
            if (!motor.enough(workCost)) {
                brake("empty");
            } else if (delay == 0) {
                Site.Result result = Site.operate(this, world, pilot, rule);
                busy = result != Site.Result.CLEAR;
                if (result == Site.Result.DONE) {
                    motor.spend(workCost);
                    delay = Math.max(1, rule.interval() - (motor.premium() ? 1 : 0));
                    entityData.set(STROKE, entityData.get(STROKE) + 1);
                    if (tickCount - poweredTicks >= 5) {
                        world.playSound(
                                null,
                                blockPosition(),
                                SoundEvents.PISTON_EXTEND,
                                SoundSource.BLOCKS,
                                .37f,
                                .74f);
                        poweredTicks = tickCount;
                    }
                }
            } else busy = true;
        }
        if (tickCount % 8 == 0 && !input.blocked()) Site.preview(this, world, pilot, rule);
        if (input.blocked() || (work && (kind == Plant.DIGGER || busy))) thrust = 0;
        if (work && kind == Plant.BORER && !busy && !input.blocked() && assist && thrust >= 0)
            thrust = 1;
        advance(world, pilot, thrust, rule);
        sync(work && !input.blocked() && (busy || thrust != 0));
        instrument(pilot);
    }

    private void advance(ServerLevel world, ServerPlayer pilot, int thrust, VehicleRule rule) {
        int moveCost = rule == null ? 0 : rule.cost(rule.moveFe(), motor.electric());
        if (thrust == 0 || rule == null || !motor.enough(moveCost)) {
            if (thrust != 0) brake("empty");
            speed = 0;
        } else {
            double target =
                    thrust * rule.speed() * (thrust < 0 ? .65 : 1) * (motor.premium() ? 1.15 : 1);
            speed += Math.max(-.025, Math.min(.025, target - speed));
        }
        double yaw = Math.toRadians(getYRot()),
                dx = -Math.sin(yaw) * speed,
                dz = Math.cos(yaw) * speed;
        var footprint = getBoundingBox().move(dx, 0, dz);
        if (!world.hasChunksAt(
                (int) Math.floor(footprint.minX),
                blockPosition().getY(),
                (int) Math.floor(footprint.minZ),
                (int) Math.floor(footprint.maxX),
                blockPosition().getY(),
                (int) Math.floor(footprint.maxZ))) {
            brake("unloaded");
            return;
        }
        if (speed == 0 && grounded() && !world.noCollision(this, footprint.move(0, -.04, 0)))
            return;
        double dy = isNoGravity() ? 0 : Math.max(-.9, getDeltaMovement().y - .08);
        setDeltaMovement(dx, dy, dz);
        double ox = getX(), oz = getZ();
        move(MoverType.SELF, getDeltaMovement());
        int traveled = (int) Math.round(Math.hypot(getX() - ox, getZ() - oz) * 1000);
        if (traveled > 0 && pilot != null && speed != 0) {
            motor.spend(moveCost);
            entityData.set(TRAVEL, entityData.get(TRAVEL) + (speed < 0 ? -traveled : traveled));
        }
        setDeltaMovement(0, grounded() ? 0 : dy, 0);
    }

    void sync(boolean working) {
        int flag =
                (working ? 1 : 0)
                        | (auxiliary ? 2 : 0)
                        | (motor.electric() ? 4 : 0)
                        | ((offset + 2) << 3);
        entityData.set(STATUS, flag);
    }

    float aim() {
        return entityData.get(AIM) * .01f;
    }

    VehiclePose pose(float fraction) {
        int status = entityData.get(STATUS);
        float turn =
                previousArm
                        + net.minecraft.util.Mth.wrapDegrees(currentArm - previousArm) * fraction;
        int lift = ((status >> 3) & 7) - 2;
        float visualLift = lift;
        var displayRule = rule();
        if (kind == Plant.DIGGER && displayRule != null)
            visualLift = (float) ((displayRule.armLength(lift) - 3.5) / .65);
        float pitch = getFirstPassenger() == null ? 24 : getFirstPassenger().getXRot();
        double angle = Math.toRadians(Math.max(-40, Math.min(64, pitch)));
        float height =
                (float)
                        Math.max(
                                -46, Math.min(34, 15 - Math.tan(angle) * (56 + visualLift * 10.4)));
        return new VehiclePose(
                kind,
                yRotO + net.minecraft.util.Mth.wrapDegrees(getYRot() - yRotO) * fraction,
                turn,
                height,
                visualLift,
                displayRule == null ? 1 : displayRule.radius(),
                (status & 1) != 0,
                (status & 2) != 0,
                (status & 4) != 0,
                (previousTravel + (currentTravel - previousTravel) * fraction) * .001f,
                previousStroke + (currentStroke - previousStroke) * fraction,
                tickCount + fraction);
    }
}
