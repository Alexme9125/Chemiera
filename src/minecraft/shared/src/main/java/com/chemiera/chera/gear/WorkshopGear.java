package com.chemiera.chera.gear;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.machine.*;
import com.chemiera.chera.machine.Instruments;
import com.machinera.mhera.equipment.ArmorEffects;
import com.machinera.mhera.power.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/** Industrial gear shares Machinera's charge and suit contracts. */
public abstract class WorkshopGear extends GearData {
    /** Creates the item after its platform has assigned registry properties. */
    public static Item make(String id, Item.Properties props) {
        if (id.equals("drive_battery")) return new PowerCell(props);
        if (!id.contains("engineering_")) return new HandTool(id, props);
        boolean fusion = id.startsWith("quantum_");
        String name = (fusion ? "quantum_" : "nano_") + id.substring(id.lastIndexOf('_') + 1);
        var piece =
                ArmorEffects.PIECES.stream()
                        .filter(row -> row.path().equals(name))
                        .findFirst()
                        .orElseThrow();
        return new Suit(piece, props, fusion);
    }

    static void operate(ServerPlayer player, ServerLevel level, String id, ItemStack held) {
        switch (id) {
            case "mine_probe", "plant_blueprint" ->
                    Instruments.engineeringTool(player, level, id, held);
            case "prospector" ->
                    Gear.say(player, Plant.survey(level, player.blockPosition()), false);
            case "assembler" ->
                    Gear.say(player, Component.translatable("info.chera.assemble"), true);
            case "pipette" -> {
                String key = player.isShiftKeyDown() ? "lane" : "step";
                putNumber(
                        held,
                        key,
                        Math.floorMod(
                                number(held, key) + 1,
                                key.equals("lane") ? 4 : Instruments.DOSES.length));
                showDose(player, held);
            }
        }
    }

    /** Shows the current inlet index, transfer size and the fluid carried by this tool. */
    public static void showDose(ServerPlayer p, ItemStack s) {
        String medium = text(s, "medium");
        Gear.say(
                p,
                Component.translatable(
                        "info.chera.dose",
                        1 + Math.floorMod(number(s, "lane"), 4),
                        Instruments.DOSES[
                                Math.floorMod(number(s, "step"), Instruments.DOSES.length)],
                        switch (medium) {
                            case "" -> Component.literal("—");
                            case "minecraft:water" ->
                                    Component.translatable("block.minecraft.water");
                            case "minecraft:lava" -> Component.translatable("block.minecraft.lava");
                            default -> Component.translatable("fluid." + medium.replace(':', '.'));
                        },
                        number(s, "held")),
                true);
    }

    private static boolean wearing(ItemStack s) {
        return s.getItem() instanceof Suit && EuItems.stored(s) > 0;
    }

    private static boolean metal(ServerLevel l, BlockPos p) {
        return l.hasChunkAt(p) && l.getBlockState(p).getSoundType() == SoundType.METAL;
    }

    /** Fixed-rate checks avoid scanning the world on every frame. */
    static void tick(ServerPlayer p, ServerLevel l) {
        if (p.isSpectator() || !p.isAlive()) return;
        ItemStack boots = p.getItemBySlot(EquipmentSlot.FEET),
                head = p.getItemBySlot(EquipmentSlot.HEAD),
                body = p.getItemBySlot(EquipmentSlot.CHEST),
                legs = p.getItemBySlot(EquipmentSlot.LEGS);
        BlockPos pos = p.blockPosition();
        if (!p.isPassenger()) {
            if (wearing(boots) && p.isShiftKeyDown() && p.getDeltaMovement().y < 0) {
                for (Direction dir : Direction.values())
                    if (metal(l, pos.relative(dir)) && EuItems.spend(boots, 10)) {
                        p.setDeltaMovement(Vec3.ZERO);
                        p.resetFallDistance();
                        break;
                    }
            }
            if (wearing(body)
                    && p.isShiftKeyDown()
                    && p.getDeltaMovement().y < 0
                    && p.getXRot() < -15
                    && EuItems.spend(body, 60)) {
                p.setDeltaMovement(0, 0, 0);
                p.resetFallDistance();
                p.hurtMarked = true;
            }
            if (wearing(legs)
                    && p.isSprinting()
                    && p.tickCount % 12 == 0
                    && EuItems.spend(legs, 48)) mobility(p);
            if (wearing(body) && p.tickCount % 5 == 0) {
                ItemStack tool = p.getMainHandItem();
                long offer = Math.min(1000, (long) EuItems.stored(body));
                if (!tool.isEmpty() && offer > 0 && FeItems.canCharge(tool)) {
                    long actual = FeItems.charge(tool, offer);
                    if (actual > 0) EuItems.spend(body, actual);
                }
            }
        }
        if (p.tickCount % 12 != 0 || !wearing(head)) return;
        if (p.isPassenger()) {
            var dir = p.getVehicle().getDirection();
            for (int i = 2; i <= 10; i++) {
                var at = pos.relative(dir, i);
                if (!l.hasChunkAt(at)) break;
                var fluid = l.getFluidState(at);
                if ((fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA))
                        && EuItems.spend(head, 40)) {
                    Gear.say(
                            p,
                            Component.translatable(
                                    fluid.is(FluidTags.LAVA)
                                            ? "info.chera.lava"
                                            : "info.chera.water",
                                    i),
                            true);
                    return;
                }
            }
        } else if (p.pick(8, 0, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            var at = hit.getBlockPos();
            if (!l.hasChunkAt(at)) return;
            if (l.getBlockEntity(at) instanceof ProcessNode n && EuItems.spend(head, 8)) {
                Gear.say(p, Instruments.readout(n), true);
            } else if (p.isShiftKeyDown() && EuItems.spend(head, 32)) {
                var dir = p.getDirection();
                for (int i = 0; i <= 4; i++) {
                    var bp = at.relative(dir, i);
                    if (!l.hasChunkAt(bp)) break;
                    var block = l.getBlockState(bp).getBlock();
                    String id = Chemiera.itemId(new ItemStack(block));
                    if (id.endsWith("_ore")
                            || id.startsWith("chera:")
                                    && com.chemiera.chera.data.Catalog.entry(id.substring(6))
                                            != null
                                    && com.chemiera.chera.data.Catalog.entry(id.substring(6))
                                            .kind()
                                            .equals("ore")) {
                        Gear.say(
                                p,
                                Component.translatable(
                                        "info.chera.ore", block.getName(), bp.toShortString()),
                                true);
                        break;
                    }
                }
            }
        }
    }

    static boolean breakFall(ServerPlayer p, double dist) {
        var boot = p.getItemBySlot(EquipmentSlot.FEET);
        return dist > 3 && wearing(boot) && EuItems.spend(boot, Math.ceil(dist) * 32);
    }

    /** Transfers charge and customizations for a single matching pair in a fusion recipe. */
    public static void upgrade(ItemStack out, Container grid) {
        if (!(out.getItem() instanceof Suit suit) || !suit.fused) return;
        ItemStack base = ItemStack.EMPTY, other = ItemStack.EMPTY;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            var s = grid.getItem(i);
            if (s.is(Chemiera.item("mhera:" + suit.piece().path()))) base = s;
            else if (s.getItem() instanceof Suit original
                    && !original.fused
                    && original.piece().slot() == suit.piece().slot()) other = s;
        }
        if (base.isEmpty() || other.isEmpty()) return;
        transferMetadata(base, out);
        EuItems.restoreEnergy(
                out,
                Math.min(
                        suit.piece().electric().capacity,
                        EuItems.stored(base) + EuItems.stored(other)));
    }
}
