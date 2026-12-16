package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

final class SpeedModule extends ClientModule {
    private static final double SPEED = 0.55;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;
        if (player.hasVehicle() || player.isGliding()) return;
        if (player.isTouchingWater() || player.isInLava()) return;

        Vec2f movement = player.input.getMovementInput();
        if (movement.x == 0.0f && movement.y == 0.0f) return;

        double yaw = Math.toRadians(player.getYaw());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double forward = movement.y;
        double left = movement.x;
        double dirX = -sin * forward + cos * left;
        double dirZ = cos * forward + sin * left;

        Vec3d velocity = player.getVelocity();
        player.setVelocity(dirX * SPEED, velocity.y, dirZ * SPEED);
    }
}
