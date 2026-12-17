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
    private static final double ORBIT_RADIUS = 5.0;
    private static final double[] RADII = {ORBIT_RADIUS, 4.0, 3.0, 2.0, 1.0};
    private static final double[] Y_OFFSETS = {0.0, -0.5, 0.5, -1.0, 1.0, -1.5, 1.5, -2.0, 2.0};
    private static final int ORBIT_STEPS_PER_TICK = 2;
    private static final double ANGLE_STEP = Math.PI / 4.0;
    private static final double ATTACK_RANGE = 6.0;
    private static final double SUPPORT_GAP = 0.55;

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
            Vec3d center = target.getEntityPos();
            orbitAngle = Math.atan2(player.getZ() - center.z, player.getX() - center.x);
            engaged = true;
        }
        orbit(client, player, world, target);
    }

    private void orbit(MinecraftClient client, ClientPlayerEntity player, ClientWorld world, LivingEntity target) {
        Vec3d center = target.getEntityPos();
        for (int step = 0; step < ORBIT_STEPS_PER_TICK; step++) {
            orbitAngle += ANGLE_STEP;
            if (orbitAngle >= Math.PI * 2.0) orbitAngle -= Math.PI * 2.0;

            Spot spot = findSpot(world, player, center, orbitAngle, target.isOnGround());
            if (spot == null) continue;

            player.setPosition(spot.x(), spot.y(), spot.z());
            player.setVelocity(Vec3d.ZERO);
            player.fallDistance = 0.0;
            player.setOnGround(spot.supported());
            CombatTargeting.aimAt(player, target.getBoundingBox().getCenter());
            player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(
                    spot.x(), spot.y(), spot.z(), player.getYaw(), player.getPitch(), spot.supported(), false
            ));
        }

        if (target.isAlive() && player.squaredDistanceTo(target) <= ATTACK_RANGE * ATTACK_RANGE) {
            CombatTargeting.aimAt(player, target.getBoundingBox().getCenter());
            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private Spot findSpot(ClientWorld world, ClientPlayerEntity player, Vec3d center, double angle, boolean targetOnGround) {
        Spot free = null;
        for (double radius : RADII) {
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            for (double dy : Y_OFFSETS) {
                double y = center.y + dy;
                Box box = playerBoxAt(player, x, y, z);
                if (!world.isBlockSpaceEmpty(player, box, false)) continue;
                if (hasSupport(world, player, box)) {
                    return new Spot(x, y, z, true);
                }
                if (free == null) {
                    free = new Spot(x, y, z, false);
                }
            }
        }
        return targetOnGround ? null : free;
    }

    private Box playerBoxAt(ClientPlayerEntity player, double x, double y, double z) {
        return player.getBoundingBox().offset(x - player.getX(), y - player.getY(), z - player.getZ());
    }

    private boolean hasSupport(ClientWorld world, ClientPlayerEntity player, Box box) {
        Box below = new Box(box.minX, box.minY - SUPPORT_GAP, box.minZ,
                box.maxX, box.minY - 0.01, box.maxZ);
        return !world.isBlockSpaceEmpty(player, below, false);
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
        player.setVelocity(Vec3d.ZERO);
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

    private record Spot(double x, double y, double z, boolean supported) {
    }
}
