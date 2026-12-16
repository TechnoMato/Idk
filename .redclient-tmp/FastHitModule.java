package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;

final class FastHitModule extends ClientModule {
    private static final double RANGE = 6.0;
    private static final int HITS_PER_TICK = 5;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;

        LivingEntity target = CombatTargeting.findNearest(client, RANGE);
        if (target == null) return;

        CombatTargeting.aimAt(player, target.getBoundingBox().getCenter());
        for (int i = 0; i < HITS_PER_TICK; i++) {
            if (!target.isAlive()) break;
            client.interactionManager.attackEntity(player, target);
        }
        player.swingHand(Hand.MAIN_HAND);
    }
}
