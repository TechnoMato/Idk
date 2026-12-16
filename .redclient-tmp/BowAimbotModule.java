package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

final class BowAimbotModule extends ClientModule {
    private static final double RANGE = 40.0;
    private static final int BOW_DRAW_TICKS = 20;

    @Override
    void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) return;
        if (!player.isAlive() || player.isSpectator()) return;
        if (client.currentScreen != null || client.isPaused()) return;
        if (!isRangedWeapon(player.getMainHandStack()) && !isRangedWeapon(player.getOffHandStack())) return;

        LivingEntity target = CombatTargeting.findNearest(client, RANGE);
        if (target == null) return;

        Vec3d aim = target.getBoundingBox().getCenter();
        double distance = Math.sqrt(player.getEyePos().squaredDistanceTo(aim));
        double drop = distance * distance * 0.003;
        CombatTargeting.aimAt(player, aim.add(0.0, drop, 0.0));

        if (player.isUsingItem() && player.getActiveItem().isOf(Items.BOW)
                && player.getItemUseTime() >= BOW_DRAW_TICKS) {
            client.interactionManager.stopUsingItem(player);
        }
    }

    private static boolean isRangedWeapon(ItemStack stack) {
        return stack.isOf(Items.BOW) || stack.isOf(Items.CROSSBOW) || stack.isOf(Items.TRIDENT);
    }
}
