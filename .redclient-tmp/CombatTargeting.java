package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

final class CombatTargeting {
    private CombatTargeting() {
    }

    static LivingEntity findNearest(MinecraftClient client, double range) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) return null;

        Box search = player.getBoundingBox().expand(range, range, range);
        LivingEntity nearest = null;
        double nearestSq = range * range;
        for (Entity entity : world.getOtherEntities(null, search,
                candidate -> candidate instanceof LivingEntity living && isEnemy(player, living))) {
            LivingEntity living = (LivingEntity) entity;
            double distanceSq = living.squaredDistanceTo(player);
            if (distanceSq < nearestSq) {
                nearestSq = distanceSq;
                nearest = living;
            }
        }
        return nearest;
    }

    static List<LivingEntity> findAll(MinecraftClient client, double range) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) return List.of();

        Box search = player.getBoundingBox().expand(range, range, range);
        List<LivingEntity> targets = new ArrayList<>();
        double rangeSq = range * range;
        for (Entity entity : world.getOtherEntities(null, search,
                candidate -> candidate instanceof LivingEntity living && isEnemy(player, living))) {
            LivingEntity living = (LivingEntity) entity;
            if (living.squaredDistanceTo(player) <= rangeSq) {
                targets.add(living);
            }
        }
        targets.sort((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)));
        return targets;
    }

    static boolean isEnemy(ClientPlayerEntity player, LivingEntity entity) {
        if (entity == player || !entity.isAlive() || entity.isSpectator()) return false;
        if (entity instanceof ArmorStandEntity) return false;
        if (entity instanceof PlayerEntity other) {
            return !other.isCreative() && !other.isSpectator();
        }
        return entity.getType().getSpawnGroup() == SpawnGroup.MONSTER;
    }

    static void aimAt(ClientPlayerEntity player, Vec3d point) {
        Vec3d eye = player.getEyePos();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-4 && Math.abs(dy) < 1.0E-4) return;
        player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        player.setPitch((float) -Math.toDegrees(Math.atan2(dy, horizontal)));
    }
}
