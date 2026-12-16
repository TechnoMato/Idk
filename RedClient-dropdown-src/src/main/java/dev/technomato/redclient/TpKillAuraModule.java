package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

final class TpKillAuraModule extends ClientModule {
    private static final double TARGET_RANGE = 8.0;
    private static final double ORBIT_RADIUS = 2.2;
    private static final int ORBIT_STEPS_PER_TICK = 4;
    private static final double ANGLE_STEP = Math.PI / 4.0;
    private static final double ATTACK_RANGE = 6.0;

    private boolean engaged;
    private Vec3d anchorPos;
    private float anchorYaw;
    private float anchorPitch;
    private double orbitAngle;
    private ClientPlayerEntity trackedPlayer;
    private ClientWorld trackedWorld;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null || client.interactionManager == null) {
            resetState();
            return;
        }
        if (player != trackedPlayer || world != trackedWorld) {
            trackedPlayer = player;
            trackedWorld = world;
            engaged = false;
            anchorPos = null;
        }
        if (!player.isAlive() || player.isSpectator()) {
            engaged = false;
            anchorPos = null;
            return;
        }
        if (client.currentScreen != null || client.isPaused()) return;

        LivingEntity target = CombatTargeting.findNearest(client, TARGET_RANGE);
        if (target == null) {
            restoreAnchor(player);
            return;
        }
        if (!engaged) {
            anchorPos = player.getEntityPos();
            anchorYaw = player.getYaw();
            anchorPitch = player.getPitch();
            orbitAngle = 0.0;
            engaged = true;
        }
        orbit(client, player, world, target);
    }

    private void orbit(MinecraftClient client, ClientPlayerEntity player, ClientWorld world, LivingEntity target) {
        Vec3d center = target.getEntityPos();
        boolean moved = false;
        for (int step = 0; step < ORBIT_STEPS_PER_TICK; step++) {
            orbitAngle += ANGLE_STEP;
            if (orbitAngle >= Math.PI * 2.0) orbitAngle -= Math.PI * 2.0;

            double x = center.x + Math.cos(orbitAngle) * ORBIT_RADIUS;
            double z = center.z + Math.sin(orbitAngle) * ORBIT_RADIUS;
            double y = center.y;
            if (!isFreeSpot(world, player, x, y, z)) {
                y = center.y + 0.25;
                if (!isFreeSpot(world, player, x, y, z)) continue;
            }

            player.setPosition(x, y, z);
            CombatTargeting.aimAt(player, target.getBoundingBox().getCenter());
            float yaw = player.getYaw();
            float pitch = player.getPitch();
            boolean onGround = target.isOnGround() && Math.abs(y - center.y) < 0.01;
            player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(x, y, z, yaw, pitch, onGround, false));
            moved = true;
        }

        if (moved && target.isAlive() && player.squaredDistanceTo(target) <= ATTACK_RANGE * ATTACK_RANGE) {
            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private boolean isFreeSpot(ClientWorld world, ClientPlayerEntity player, double x, double y, double z) {
        Box box = player.getBoundingBox().offset(x - player.getX(), y - player.getY(), z - player.getZ());
        return world.isSpaceEmpty(player, box);
    }

    private void restoreAnchor(ClientPlayerEntity player) {
        if (!engaged) return;
        Vec3d anchor = anchorPos;
        float yaw = anchorYaw;
        float pitch = anchorPitch;
        engaged = false;
        anchorPos = null;
        if (anchor == null || !player.isAlive() || player.isSpectator()) return;

        player.setPosition(anchor.x, anchor.y, anchor.z);
        player.setYaw(yaw);
        player.setPitch(pitch);
        player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(
                anchor.x, anchor.y, anchor.z, yaw, pitch, player.isOnGround(), false
        ));
    }

    @Override
    void onDisabled(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            resetState();
            return;
        }
        if (client.player != trackedPlayer || client.world != trackedWorld) {
            resetState();
            return;
        }
        restoreAnchor(client.player);
    }

    @Override
    void resetState() {
        engaged = false;
        anchorPos = null;
        trackedPlayer = null;
        trackedWorld = null;
    }
}
