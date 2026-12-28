package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.vehicle.Fleet;
import com.machinera.mhera.access.MachineAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Maintenance tools use the controller's permissions and never mutate an unloaded block. */
public final class Instruments {
    private Instruments() {}

    public static final int[] DOSES = {25, 50, 100, 250, 500, 1000};

    /** Shared controller dispatch. Each loader maps the result to its own interaction contract. */
    static boolean useController(
            Level level, BlockPos pos, Player player, InteractionHand hand, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof ProcessNode node)) return false;
        if (interact(node, player, hand)) return true;
        if (player instanceof ServerPlayer serverPlayer
                && !node.exchangeHeldFluid(player, hand, side)) node.open(serverPlayer);
        return true;
    }

    /** Reports an unavailable lane, or moves exactly the amount accepted by both sides. */
    public static boolean interact(ProcessNode node, Player player, InteractionHand hand) {
        if (WorkshopControl.interact(node, player, hand)) return true;
        ItemStack held = player.getItemInHand(hand);
        boolean probe = held.is(Chemiera.item("mine_probe"));
        boolean blueprint = held.is(Chemiera.item("plant_blueprint"));
        if (node.mining != null || probe || blueprint) {
            if (player instanceof ServerPlayer p
                    && node.getLevel() instanceof ServerLevel level
                    && node.stillValid(p)
                    && MachineAccess.mayConfigure(node, p)) {
                if (blueprint) WorkshopPlans.use(node, level, p, held);
                else if (node.mining != null) node.mining.bind(level, p, probe);
                else if (probe) Mining.report(level, node.getBlockPos(), p);
            }
            if (probe || blueprint) return true;
        }
        if (Electronics.use(node, player, hand)) return true;
        if (MachineRules.program(node, player, hand)) return true;
        var stack = player.getItemInHand(hand);
        boolean meter = stack.is(Chemiera.item("pipette"));
        if (!meter && !stack.is(Chemiera.item("assembler"))) return false;
        if (!(player instanceof ServerPlayer p) || !(node.getLevel() instanceof ServerLevel level))
            return true;
        if (!node.stillValid(p)
                || !MachineAccess.mayConfigure(node, p)
                || !p.mayBuild()
                || !level.mayInteract(p, node.getBlockPos())) return true;
        if (meter) transfer(node, p, stack);
        else assemble(node, level, p);
        return true;
    }

    /** Standalone core survey and blueprint mode selection for both branches of the item API. */
    public static void engineeringTool(
            ServerPlayer p, ServerLevel level, String id, ItemStack tool) {
        if (id.equals("mine_probe")) Mining.report(level, p.blockPosition(), p);
        else WorkshopPlans.mode(p, tool);
    }

    private static void transfer(ProcessNode node, ServerPlayer p, ItemStack stack) {
        var bank = node.tanks;
        int dose = DOSES[Math.floorMod(Gear.number(stack, "step"), DOSES.length)];
        int amount = Math.max(0, Math.min(1000, Gear.number(stack, "held")));
        String name = Gear.text(stack, "medium");
        int lane = Math.floorMod(Gear.number(stack, "lane"), 4);
        boolean drain = amount == 0 || p.isShiftKeyDown();
        if (drain) {
            if (p.isShiftKeyDown() && node.reserved()) {
                Gear.say(p, Component.translatable("gui.chera.running"), true);
                return;
            }
            int at = lane + (p.isShiftKeyDown() ? 0 : 4);
            if (amount < 1000
                    && bank.count(at) > 0
                    && (amount == 0 || bank.id(at).equals(name))
                    && bank.capacity(at) > 0) {
                name = bank.id(at);
                int moved = Math.min(bank.count(at), Math.min(1000 - amount, dose));
                bank.set(at, name, bank.count(at) - moved);
                amount += moved;
            }
        } else {
            amount -= bank.insert(lane, name, Math.min(amount, dose), true);
        }
        Gear.putNumber(stack, "held", amount);
        Gear.putText(stack, "medium", amount == 0 ? "" : name);
        node.setChanged();
        Gear.showDose(p, stack);
    }

    private static void assemble(ProcessNode node, ServerLevel level, ServerPlayer player) {
        var plan = Plant.plan(node);
        int placed = 0;
        for (var part : plan) {
            BlockPos pos = part.pos();
            var block = Chemiera.block(part.block());
            if (!level.hasChunkAt(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(player, pos)
                    || !level.isInWorldBounds(pos)) break;
            var old = level.getBlockState(pos);
            if (old.is(block)) continue;
            if (player.isShiftKeyDown()
                    || !old.isAir()
                    || !level.isUnobstructed(
                            block.defaultBlockState(),
                            pos,
                            net.minecraft.world.phys.shapes.CollisionContext.empty())) {
                Gear.say(
                        player,
                        Component.translatable(
                                "info.chera.missing", block.getName(), pos.toShortString()),
                        true);
                return;
            }
            ItemStack supply = ItemStack.EMPTY;
            for (int i = 0; i < 36; ++i)
                if (player.getInventory().getItem(i).is(block.asItem())) {
                    supply = player.getInventory().getItem(i);
                    break;
                }
            if (!player.isCreative() && supply.isEmpty()) {
                Gear.say(
                        player,
                        Component.translatable(
                                "info.chera.missing", block.getName(), pos.toShortString()),
                        true);
                return;
            }
            if (!Fleet.place(level, player, pos, block.defaultBlockState())) break;
            if (!player.isCreative()) supply.shrink(1);
            ++placed;
        }
        Gear.say(player, Component.translatable("info.chera.built", placed, plan.size()), true);
    }

    /** Returns fault text without exposing the contents of private inventories. */
    public static Component readout(ProcessNode node) {
        int s = node.value(8);
        int index = s - ProcessNode.OIL;
        String key =
                index > 0 && index < Plant.STATUS.length
                        ? "gui.chera.oil." + Plant.STATUS[index]
                        : "info.chera.fault." + (s >= 0 && s <= 10 ? s : 0);
        return Component.translatable(
                "info.chera.monitor",
                node.getDisplayName(),
                node.feStored(),
                Component.translatable(key));
    }
}
