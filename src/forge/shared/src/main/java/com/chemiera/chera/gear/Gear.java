package com.chemiera.chera.gear;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Registers equipment behavior. */
public final class Gear extends WorkshopGear {
    /** Register player equipment events on the game bus. */
    public static void install() {
        var game = MinecraftForge.EVENT_BUS;
        game.addListener(
                (TickEvent.PlayerTickEvent ev) -> {
                    if (ev.phase == TickEvent.Phase.END && ev.player instanceof ServerPlayer p)
                        tick(p, server(p));
                });
        game.addListener(
                (LivingFallEvent ev) -> {
                    if (ev.getEntity() instanceof ServerPlayer p && breakFall(p, ev.getDistance()))
                        ev.setCanceled(true);
                });
        game.addListener(
                (PlayerEvent.ItemCraftedEvent ev) -> upgrade(ev.getCrafting(), ev.getInventory()));
    }
}
