package dev.technomato.redclient;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class CrystalAuraModule extends ClientModule {
    private static final double TARGET_RANGE = 4.8;
    private static final double MIN_SELF_DISTANCE = 2.0;
    private static final double MAX_TARGET_CRYSTAL_DISTANCE = 4.0;
    private static final double MAX_EXISTING_CRYSTAL_DISTANCE = 3.5;
    private static final double MAX_ATTACK_DISTANCE = 4.8;
    private static final double REACH_TOLERANCE = 0.25;
    private static final int CONFIRM_TIMEOUT_TICKS = 20;

    private enum State {
        IDLE,
        PREPARE_OBSIDIAN,
        WAIT_OBSIDIAN,
        PREPARE_CRYSTAL,
        WAIT_CRYSTAL,
        ATTACK
    }

    private State state = State.IDLE;
    private ClientPlayerEntity trackedPlayer;
    private ClientWorld trackedWorld;
    private LivingEntity target;
    private BlockPos basePos;
    private BlockPos crystalPos;
    private EndCrystalEntity crystal;
    private boolean baseNeedsObsidian;
    private long tick;
    private long nextActionTick;
    private long stateDeadline;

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
            clearPlan();
        }
        if (!player.isAlive() || player.isSpectator()) {
            clearPlan();
            return;
        }
        if (client.currentScreen != null || client.isPaused()) return;

        tick++;
        if (tick < nextActionTick) return;

        switch (state) {
            case IDLE -> startPlan(client, player, world);
            case PREPARE_OBSIDIAN -> prepareObsidian(client, player, world);
            case WAIT_OBSIDIAN -> confirmObsidian(player, world);
            case PREPARE_CRYSTAL -> prepareCrystal(client, player, world);
            case WAIT_CRYSTAL -> confirmCrystal(player, world);
            case ATTACK -> attackCrystal(client, player, world);
        }
    }

    @Override
    void onDisabled(MinecraftClient client) {
        clearPlan();
    }

    @Override
    void resetState() {
        clearPlan();
        trackedPlayer = null;
        trackedWorld = null;
        tick = 0;
    }

    private void clearPlan() {
        state = State.IDLE;
        target = null;
        basePos = null;
        crystalPos = null;
        crystal = null;
        baseNeedsObsidian = false;
        nextActionTick = 0;
        stateDeadline = 0;
    }

    private void startPlan(MinecraftClient client, ClientPlayerEntity player, ClientWorld world) {
        LivingEntity enemy = CombatTargeting.findNearest(client, TARGET_RANGE);
        if (enemy == null) {
            nextActionTick = tick + 2;
            return;
        }

        EndCrystalEntity existing = findExistingCrystal(player, world, enemy);
        if (existing != null) {
            target = enemy;
            crystal = existing;
            crystalPos = existing.getBlockPos();
            state = State.ATTACK;
            nextActionTick = tick;
            return;
        }

        if (InventoryHelper.findAnywhere(player.getInventory(), Items.END_CRYSTAL) < 0) {
            nextActionTick = tick + 4;
            return;
        }
        boolean hasObsidian = InventoryHelper.findAnywhere(player.getInventory(), Items.OBSIDIAN) >= 0;
        Placement placement = findPlacement(player, world, enemy, hasObsidian);
        if (placement == null) {
            nextActionTick = tick + 2;
            return;
        }

        target = enemy;
        basePos = placement.base();
        crystalPos = placement.crystalPos();
        baseNeedsObsidian = placement.needsObsidian();
        state = baseNeedsObsidian ? State.PREPARE_OBSIDIAN : State.PREPARE_CRYSTAL;
        nextActionTick = tick;
    }

    private void prepareObsidian(MinecraftClient client, ClientPlayerEntity player, ClientWorld world) {
        if (basePos == null || crystalPos == null) {
            clearPlan();
            return;
        }
        BlockState baseState = world.getBlockState(basePos);
        if (baseState.isOf(Blocks.OBSIDIAN) || baseState.isOf(Blocks.BEDROCK)) {
            state = State.PREPARE_CRYSTAL;
            nextActionTick = tick;
            return;
        }
        if (!inReach(player, basePos.toBottomCenterPos())) {
            clearPlan();
            return;
        }

        int item = InventoryHelper.ensureHotbarItem(client, player, Items.OBSIDIAN,
                Items.END_CRYSTAL, Items.TOTEM_OF_UNDYING);
        if (item == InventoryHelper.SWAP_BUSY) {
            nextActionTick = tick + 1;
            return;
        }
        if (item < 0) {
            clearPlan();
            return;
        }
        if (item == InventoryHelper.ITEM_SWAPPED) {
            nextActionTick = tick + 2;
            return;
        }

        BlockPos supportPos = basePos.down();
        BlockState support = world.getBlockState(supportPos);
        baseState = world.getBlockState(basePos);
        if (!baseState.isReplaceable() || !baseState.getFluidState().isEmpty()
                || !support.isSideSolidFullSquare(world, supportPos, Direction.UP)
                || !world.getBlockState(crystalPos).isAir()
                || !hasCrystalSpace(world, crystalPos)) {
            clearPlan();
            return;
        }

        Vec3d hitVec = supportPos.toCenterPos().add(0, 0.5, 0);
        CombatTargeting.aimAt(player, hitVec);
        ActionResult result = client.interactionManager.interactBlock(player, Hand.MAIN_HAND,
                new BlockHitResult(hitVec, Direction.UP, supportPos, false));
        if (!result.isAccepted()) {
            clearPlan();
            return;
        }
        player.swingHand(Hand.MAIN_HAND);
        state = State.WAIT_OBSIDIAN;
        nextActionTick = tick + 2;
        stateDeadline = tick + CONFIRM_TIMEOUT_TICKS;
    }

    private void confirmObsidian(ClientPlayerEntity player, ClientWorld world) {
        if (basePos == null || crystalPos == null) {
            clearPlan();
            return;
        }
        BlockState baseState = world.getBlockState(basePos);
        if (baseState.isOf(Blocks.OBSIDIAN) || baseState.isOf(Blocks.BEDROCK)) {
            state = State.PREPARE_CRYSTAL;
            nextActionTick = tick;
            return;
        }
        if (tick >= stateDeadline) {
            clearPlan();
            return;
        }
        nextActionTick = tick + 1;
    }

    private void prepareCrystal(MinecraftClient client, ClientPlayerEntity player, ClientWorld world) {
        if (basePos == null || crystalPos == null) {
            clearPlan();
            return;
        }
        BlockState baseState = world.getBlockState(basePos);
        if (!baseState.isOf(Blocks.OBSIDIAN) && !baseState.isOf(Blocks.BEDROCK)) {
            if (baseNeedsObsidian) {
                state = State.PREPARE_OBSIDIAN;
                nextActionTick = tick;
            } else {
                clearPlan();
            }
            return;
        }
        if (!inReach(player, crystalPos.toBottomCenterPos())) {
            clearPlan();
            return;
        }
        if (!world.getBlockState(crystalPos).isAir() || !hasCrystalSpace(world, crystalPos)) {
            clearPlan();
            return;
        }

        int item = InventoryHelper.ensureHotbarItem(client, player, Items.END_CRYSTAL,
                Items.OBSIDIAN, Items.TOTEM_OF_UNDYING);
        if (item == InventoryHelper.SWAP_BUSY) {
            nextActionTick = tick + 1;
            return;
        }
        if (item < 0) {
            clearPlan();
            return;
        }
        if (item == InventoryHelper.ITEM_SWAPPED) {
            nextActionTick = tick + 2;
            return;
        }

        Vec3d hitVec = basePos.toCenterPos().add(0, 0.5, 0);
        CombatTargeting.aimAt(player, hitVec);
        ActionResult result = client.interactionManager.interactBlock(player, Hand.MAIN_HAND,
                new BlockHitResult(hitVec, Direction.UP, basePos, false));
        if (!result.isAccepted()) {
            clearPlan();
            return;
        }
        player.swingHand(Hand.MAIN_HAND);
        state = State.WAIT_CRYSTAL;
        nextActionTick = tick + 2;
        stateDeadline = tick + CONFIRM_TIMEOUT_TICKS;
    }

    private void confirmCrystal(ClientPlayerEntity player, ClientWorld world) {
        if (crystalPos == null) {
            clearPlan();
            return;
        }
        EndCrystalEntity found = findCrystalAt(world, crystalPos);
        if (found != null) {
            crystal = found;
            state = State.ATTACK;
            nextActionTick = tick;
            return;
        }
        if (tick >= stateDeadline) {
            clearPlan();
            return;
        }
        nextActionTick = tick + 1;
    }

    private void attackCrystal(MinecraftClient client, ClientPlayerEntity player, ClientWorld world) {
        EndCrystalEntity current = crystal;
        if ((current == null || !current.isAlive()) && crystalPos != null) {
            current = findCrystalAt(world, crystalPos);
        }
        if (current == null || !current.isAlive()) {
            clearPlan();
            return;
        }
        Vec3d center = current.getBoundingBox().getCenter();
        if (player.getEyePos().squaredDistanceTo(center) > MAX_ATTACK_DISTANCE * MAX_ATTACK_DISTANCE) {
            clearPlan();
            return;
        }
        CombatTargeting.aimAt(player, center);
        client.interactionManager.attackEntity(player, current);
        player.swingHand(Hand.MAIN_HAND);
        clearPlan();
        nextActionTick = tick + 4;
    }

    private Placement findPlacement(ClientPlayerEntity player, ClientWorld world, LivingEntity enemy, boolean hasObsidian) {
        BlockPos center = enemy.getBlockPos();
        Vec3d targetCenter = enemy.getBoundingBox().getCenter();
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange() + REACH_TOLERANCE;
        double reachSq = reach * reach;
        double minSelfSq = MIN_SELF_DISTANCE * MIN_SELF_DISTANCE;

        Placement best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos base = center.add(dx, dy, dz);
                    BlockPos crystalPos = base.up();
                    if (!world.isInBuildLimit(base) || !world.isInBuildLimit(crystalPos)) continue;

                    BlockState baseState = world.getBlockState(base);
                    boolean ready = baseState.isOf(Blocks.OBSIDIAN) || baseState.isOf(Blocks.BEDROCK);
                    boolean needsObsidian;
                    if (ready) {
                        needsObsidian = false;
                    } else {
                        if (!hasObsidian || !baseState.isReplaceable() || !baseState.getFluidState().isEmpty()) continue;
                        BlockPos supportPos = base.down();
                        if (!world.isInBuildLimit(supportPos)
                                || !world.getBlockState(supportPos).isSideSolidFullSquare(world, supportPos, Direction.UP)) {
                            continue;
                        }
                        needsObsidian = true;
                    }

                    if (!world.getBlockState(crystalPos).isAir() || !hasCrystalSpace(world, crystalPos)) continue;
                    if (eye.squaredDistanceTo(crystalPos.toBottomCenterPos()) > reachSq) continue;

                    Vec3d crystalCenter = crystalPos.toCenterPos().add(0, 0.5, 0);
                    if (eye.squaredDistanceTo(crystalCenter) < minSelfSq) continue;
                    double targetSq = crystalCenter.squaredDistanceTo(targetCenter);
                    if (targetSq > MAX_TARGET_CRYSTAL_DISTANCE * MAX_TARGET_CRYSTAL_DISTANCE) continue;

                    double score = targetSq + (ready ? -0.2 : 0.0) + (needsObsidian ? 0.05 : 0.0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = new Placement(base, crystalPos, needsObsidian);
                    }
                }
            }
        }
        return best;
    }

    private EndCrystalEntity findExistingCrystal(ClientPlayerEntity player, ClientWorld world, LivingEntity enemy) {
        Box search = enemy.getBoundingBox().expand(3.0, 2.5, 3.0);
        Vec3d eye = player.getEyePos();
        Vec3d targetCenter = enemy.getBoundingBox().getCenter();
        EndCrystalEntity best = null;
        double bestSq = Double.MAX_VALUE;
        for (Entity entity : world.getOtherEntities(null, search,
                candidate -> candidate instanceof EndCrystalEntity crystal && crystal.isAlive())) {
            EndCrystalEntity current = (EndCrystalEntity) entity;
            Vec3d center = current.getBoundingBox().getCenter();
            double targetSq = center.squaredDistanceTo(targetCenter);
            double selfSq = eye.squaredDistanceTo(center);
            if (targetSq > MAX_EXISTING_CRYSTAL_DISTANCE * MAX_EXISTING_CRYSTAL_DISTANCE) continue;
            if (selfSq < MIN_SELF_DISTANCE * MIN_SELF_DISTANCE) continue;
            if (selfSq > MAX_ATTACK_DISTANCE * MAX_ATTACK_DISTANCE) continue;
            if (targetSq < bestSq) {
                bestSq = targetSq;
                best = current;
            }
        }
        return best;
    }

    private EndCrystalEntity findCrystalAt(ClientWorld world, BlockPos pos) {
        Box search = new Box(pos).expand(1.0, 2.0, 1.0);
        for (Entity entity : world.getOtherEntities(null, search,
                candidate -> candidate instanceof EndCrystalEntity crystal
                        && crystal.isAlive()
                        && crystal.getBlockPos().equals(pos))) {
            return (EndCrystalEntity) entity;
        }
        return null;
    }

    private boolean hasCrystalSpace(ClientWorld world, BlockPos pos) {
        Box box = new Box(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 2.0, pos.getZ() + 1.0);
        return world.getOtherEntities(null, box, entity -> true).isEmpty();
    }

    private boolean inReach(ClientPlayerEntity player, Vec3d point) {
        double reach = player.getBlockInteractionRange() + REACH_TOLERANCE;
        return player.getEyePos().squaredDistanceTo(point) <= reach * reach;
    }

    private record Placement(BlockPos base, BlockPos crystalPos, boolean needsObsidian) {
    }
}
