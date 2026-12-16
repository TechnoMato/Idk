package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;

final class ReachModule extends ClientModule {
    private static final double VANILLA_REACH = 3.0;
    private static final double REACH_BONUS = 3.0;

    private ClientPlayerEntity modifiedPlayer;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            restore();
            return;
        }
        if (modifiedPlayer == player) return;

        restore();
        EntityAttributeInstance attribute = player.getAttributeInstance(EntityAttributes.ENTITY_INTERACTION_RANGE);
        if (attribute == null) return;
        attribute.setBaseValue(VANILLA_REACH + REACH_BONUS);
        modifiedPlayer = player;
    }

    @Override
    void onDisabled(MinecraftClient client) {
        restore();
    }

    @Override
    void resetState() {
        modifiedPlayer = null;
    }

    private void restore() {
        if (modifiedPlayer == null) return;
        EntityAttributeInstance attribute = modifiedPlayer.getAttributeInstance(EntityAttributes.ENTITY_INTERACTION_RANGE);
        if (attribute != null) attribute.setBaseValue(VANILLA_REACH);
        modifiedPlayer = null;
    }
}
