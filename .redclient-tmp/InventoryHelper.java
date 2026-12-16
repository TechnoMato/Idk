package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

import java.util.function.Predicate;

final class InventoryHelper {
    static final int ITEM_READY = 0;
    static final int ITEM_SWAPPED = 1;
    static final int ITEM_MISSING = -1;
    static final int SWAP_BUSY = -2;

    private static final int SWAP_COOLDOWN_TICKS = 2;

    private static int swapCooldown;

    private InventoryHelper() {
    }

    static void tick() {
        if (swapCooldown > 0) swapCooldown--;
    }

    static boolean canSwap() {
        return swapCooldown <= 0;
    }

    static int findAnywhere(PlayerInventory inventory, Item item) {
        int slot = findInHotbar(inventory, item);
        if (slot >= 0) return slot;
        return findInMain(inventory, item);
    }

    static int findInHotbar(PlayerInventory inventory, Item item) {
        for (int slot = 0; slot < PlayerInventory.HOTBAR_SIZE; slot++) {
            if (inventory.getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    static int findInMain(PlayerInventory inventory, Item item) {
        for (int slot = PlayerInventory.HOTBAR_SIZE; slot < PlayerInventory.MAIN_SIZE; slot++) {
            if (inventory.getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    static int findTotemSlot(PlayerInventory inventory) {
        int slot = findInMain(inventory, Items.TOTEM_OF_UNDYING);
        if (slot >= 0) return slot;
        return findInHotbar(inventory, Items.TOTEM_OF_UNDYING);
    }

    static int toScreenSlot(int inventorySlot) {
        if (inventorySlot < PlayerInventory.HOTBAR_SIZE) {
            return PlayerScreenHandler.HOTBAR_START + inventorySlot;
        }
        return inventorySlot;
    }

    static void selectHotbarSlot(ClientPlayerEntity player, int hotbarSlot) {
        if (player.getInventory().getSelectedSlot() == hotbarSlot) return;
        player.getInventory().setSelectedSlot(hotbarSlot);
        player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(hotbarSlot));
    }

    static boolean swapSlot(MinecraftClient client, ClientPlayerEntity player, int screenSlot, int swapButton) {
        if (!canSwap() || client.interactionManager == null) return false;
        if (player.currentScreenHandler != player.playerScreenHandler) return false;
        if (!player.currentScreenHandler.getCursorStack().isEmpty()) return false;
        client.interactionManager.clickSlot(
                player.currentScreenHandler.syncId,
                screenSlot,
                swapButton,
                SlotActionType.SWAP,
                player
        );
        swapCooldown = SWAP_COOLDOWN_TICKS;
        return true;
    }

    static int ensureHotbarItem(MinecraftClient client, ClientPlayerEntity player, Item item, Item... protectedItems) {
        return ensureHotbarItem(client, player, stack -> stack.isOf(item), protectedItems);
    }

    static int ensureHotbarItem(MinecraftClient client, ClientPlayerEntity player, Predicate<ItemStack> filter, Item... protectedItems) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < PlayerInventory.HOTBAR_SIZE; slot++) {
            if (filter.test(inventory.getStack(slot))) {
                selectHotbarSlot(player, slot);
                return ITEM_READY;
            }
        }

        int sourceSlot = -1;
        for (int slot = PlayerInventory.HOTBAR_SIZE; slot < PlayerInventory.MAIN_SIZE; slot++) {
            if (filter.test(inventory.getStack(slot))) {
                sourceSlot = slot;
                break;
            }
        }
        if (sourceSlot < 0) return ITEM_MISSING;

        int destination = chooseHotbarSlot(inventory, protectedItems);
        if (destination < 0) return ITEM_MISSING;

        if (!swapSlot(client, player, toScreenSlot(sourceSlot), destination)) return SWAP_BUSY;
        selectHotbarSlot(player, destination);
        return ITEM_SWAPPED;
    }

    private static int chooseHotbarSlot(PlayerInventory inventory, Item... protectedItems) {
        int selected = inventory.getSelectedSlot();
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < PlayerInventory.HOTBAR_SIZE; slot++) {
                if (pass == 0 && slot == selected) continue;
                if (inventory.getStack(slot).isEmpty()) return slot;
            }
            for (int slot = 0; slot < PlayerInventory.HOTBAR_SIZE; slot++) {
                if (pass == 0 && slot == selected) continue;
                if (!isProtected(inventory, slot, protectedItems)) return slot;
            }
        }
        return -1;
    }

    private static boolean isProtected(PlayerInventory inventory, int slot, Item... protectedItems) {
        ItemStack stack = inventory.getStack(slot);
        if (stack.isEmpty()) return false;
        for (Item item : protectedItems) {
            if (stack.isOf(item)) return true;
        }
        return false;
    }
}
