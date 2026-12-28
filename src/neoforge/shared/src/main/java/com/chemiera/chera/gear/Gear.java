package com.chemiera.chera.gear;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Registers equipment behavior. */
public final class Gear extends WorkshopGear {
    /** Register player equipment events on the game bus. */
    public static void install() {
        var game = NeoForge.EVENT_BUS;
        game.addListener(
                PlayerTickEvent.Post.class,
                ev -> {
                    if (ev.getEntity() instanceof ServerPlayer p) tick(p, server(p));
                });
        game.addListener(
                LivingFallEvent.class,
                ev -> {
                    if (ev.getEntity() instanceof ServerPlayer p && breakFall(p, ev.getDistance()))
                        ev.setCanceled(true);
                });
        game.addListener(
                PlayerEvent.ItemCraftedEvent.class,
                ev -> upgrade(ev.getCrafting(), ev.getInventory()));
    }
}
