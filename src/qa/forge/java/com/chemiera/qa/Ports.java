package com.chemiera.qa;

import com.chemiera.chera.vehicle.RigEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.util.FakePlayer;

final class Ports {
    private Ports() {}

    static void silkTouch(ServerLevel level, net.minecraft.world.item.ItemStack tool) {
        tool.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
    }

    static ServerPlayer operator(ServerLevel level) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ChemDriver"));
    }

    static ServerPlayer driver(net.minecraft.gametest.framework.GameTestHelper helper) {
        return operator(helper.getLevel());
    }

    static void use(RigEntity rig, ServerPlayer player) {
        rig.interact(player, InteractionHand.MAIN_HAND);
    }
}
