package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerAbilities;

final class FlyModule extends ClientModule {
    private ClientPlayerEntity trackedPlayer;
    private ClientWorld trackedWorld;
    private boolean active;
    private boolean savedFlying;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) {
            resetState();
            return;
        }
        if (player != trackedPlayer || world != trackedWorld) {
            trackedPlayer = player;
            trackedWorld = world;
            active = false;
            savedFlying = false;
        }
        if (!player.isAlive() || player.isSpectator()) {
            restore(player);
            return;
        }
        if (client.currentScreen != null || client.isPaused()) return;
        if (player.hasVehicle()) return;

        PlayerAbilities abilities = player.getAbilities();
        if (!active) {
            savedFlying = abilities.flying;
            active = true;
        }
        if (!player.isOnGround() && !abilities.flying) {
            abilities.flying = true;
        }
        if (abilities.flying) {
            player.fallDistance = 0.0;
        }
    }

    private void restore(ClientPlayerEntity player) {
        if (!active) return;
        active = false;
        if (player == null || player != trackedPlayer) return;
        PlayerAbilities abilities = player.getAbilities();
        boolean restoreFlying = savedFlying && !player.isOnGround();
        if (abilities.flying != restoreFlying) {
            abilities.flying = restoreFlying;
            player.sendAbilitiesUpdate();
        }
    }

    @Override
    void onDisabled(MinecraftClient client) {
        if (client == null || client.player == null || client.player != trackedPlayer) {
            resetState();
            return;
        }
        restore(client.player);
    }

    @Override
    void resetState() {
        active = false;
        savedFlying = false;
        trackedPlayer = null;
        trackedWorld = null;
    }
}
