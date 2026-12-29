package com.chemiera.qa;

import com.chemiera.chera.vehicle.RigEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.util.FakePlayer;

final class Ports {
    private Ports() {}

    static void silkTouch(ServerLevel level, net.minecraft.world.item.ItemStack tool) {
        tool.enchant(
                level.registryAccess()
                        .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH),
                1);
    }

    static ServerPlayer operator(ServerLevel level) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ChemDriver"));
    }

    static ServerPlayer driver(net.minecraft.gametest.framework.GameTestHelper helper) {
        // Use an offline connection. A NeoForge automation FakePlayer refuses to ride,
        // and the login helper has no remote client to negotiate addon payloads.
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "ChemDriver");
        var player =
                new ServerPlayer(
                        level.getServer(), level, profile, ClientInformation.createDefault());
        var link = new Connection(PacketFlow.SERVERBOUND);
        player.connection =
                new ServerGamePacketListenerImpl(
                        level.getServer(),
                        link,
                        player,
                        CommonListenerCookie.createInitial(profile, false));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        return player;
    }

    static void use(RigEntity rig, ServerPlayer player) {
        rig.interact(player, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO);
    }
}
