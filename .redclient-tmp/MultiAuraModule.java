package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;

import java.util.List;

final class MultiAuraModule extends ClientModule {
    private static final double RANGE = 6.0;
    private static final int MAX_TARGETS = 16;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;

        List<LivingEntity> targets = CombatTargeting.findAll(client, RANGE);
        if (targets.isEmpty()) return;

        CombatTargeting.aimAt(player, targets.get(0).getBoundingBox().getCenter());
        int count = Math.min(targets.size(), MAX_TARGETS);
        for (int i = 0; i < count; i++) {
            LivingEntity target = targets.get(i);
            if (!target.isAlive()) continue;
            client.interactionManager.attackEntity(player, target);
        }
        player.swingHand(Hand.MAIN_HAND);
    }
}
