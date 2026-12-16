package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

final class NoFallModule extends ClientModule {
    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;
        if (player.isOnGround() || player.isGliding() || player.getAbilities().flying) return;
        if (player.getVelocity().y > -0.4) return;

        player.fallDistance = 0.0;
        player.networkHandler.sendPacket(
                new PlayerMoveC2SPacket.OnGroundOnly(true, player.horizontalCollision)
        );
    }
}
