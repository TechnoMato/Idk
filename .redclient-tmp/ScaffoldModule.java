package dev.technomato.redclient;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class ScaffoldModule extends ClientModule {
    private static final int CONFIRM_TIMEOUT_TICKS = 10;

    private ClientPlayerEntity trackedPlayer;
    private ClientWorld trackedWorld;
    private BlockPos pendingPos;
    private int pendingTicks;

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
            pendingPos = null;
            pendingTicks = 0;
        }
        if (!player.isAlive() || player.isSpectator()) {
            pendingPos = null;
            return;
        }
        if (client.currentScreen != null || client.isPaused()) return;
        if (player.hasVehicle()) return;

        BlockPos target = player.getBlockPos().down();
        if (!world.isInBuildLimit(target)) return;

        if (pendingPos != null) {
            if (!pendingPos.equals(target)) {
                pendingPos = null;
                pendingTicks = 0;
            } else if (world.getBlockState(pendingPos).isReplaceable()
                    && pendingTicks < CONFIRM_TIMEOUT_TICKS) {
                pendingTicks++;
                return;
            } else {
                pendingPos = null;
                pendingTicks = 0;
            }
        }

        BlockState targetState = world.getBlockState(target);
        if (!targetState.isReplaceable() || !targetState.getFluidState().isEmpty()) return;

        Box targetBox = new Box(target).contract(0.05);
        if (!world.getOtherEntities(null, targetBox,
                entity -> entity instanceof LivingEntity && !entity.isSpectator()).isEmpty()) {
            return;
        }

        Support support = findSupport(player, world, target);
        if (support == null) return;

        int item = InventoryHelper.ensureHotbarItem(
                client,
                player,
                ScaffoldModule::isPlaceableBlock,
                Items.TOTEM_OF_UNDYING
        );
        if (item == InventoryHelper.SWAP_BUSY) return;
        if (item < 0) return;
        if (item == InventoryHelper.ITEM_SWAPPED) return;

        CombatTargeting.aimAt(player, support.hitVec());
        ActionResult result = client.interactionManager.interactBlock(
                player,
                Hand.MAIN_HAND,
                new BlockHitResult(support.hitVec(), support.face(), support.pos(), false)
        );
        if (!result.isAccepted()) return;
        player.swingHand(Hand.MAIN_HAND);
        pendingPos = target;
        pendingTicks = 0;
    }

    private static boolean isPlaceableBlock(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        return blockItem.getBlock().getDefaultState().isOpaqueFullCube();
    }

    private Support findSupport(ClientPlayerEntity player, ClientWorld world, BlockPos target) {
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange() + 0.25;
        double reachSq = reach * reach;
        Support best = null;
        double bestSq = Double.MAX_VALUE;
        for (Direction dir : Direction.values()) {
            BlockPos supportPos = target.offset(dir);
            if (!world.isInBuildLimit(supportPos)) continue;
            Direction face = dir.getOpposite();
            BlockState supportState = world.getBlockState(supportPos);
            if (!supportState.isSideSolidFullSquare(world, supportPos, face)) continue;
            Vec3d hitVec = supportPos.toCenterPos().add(Vec3d.of(face.getVector()).multiply(0.5));
            double distanceSq = eye.squaredDistanceTo(hitVec);
            if (distanceSq > reachSq) continue;
            if (distanceSq < bestSq) {
                bestSq = distanceSq;
                best = new Support(supportPos, face, hitVec);
            }
        }
        return best;
    }

    @Override
    void onDisabled(MinecraftClient client) {
        pendingPos = null;
        pendingTicks = 0;
    }

    @Override
    void resetState() {
        pendingPos = null;
        pendingTicks = 0;
        trackedPlayer = null;
        trackedWorld = null;
    }

    private record Support(BlockPos pos, Direction face, Vec3d hitVec) {
    }
}
