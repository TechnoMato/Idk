package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;

final class AutoTotemModule extends ClientModule {
    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;

        int source = InventoryHelper.findTotemSlot(player.getInventory());
        if (source < 0) return;

        InventoryHelper.swapSlot(
                client,
                player,
                InventoryHelper.toScreenSlot(source),
                PlayerInventory.OFF_HAND_SLOT
        );
    }
}
