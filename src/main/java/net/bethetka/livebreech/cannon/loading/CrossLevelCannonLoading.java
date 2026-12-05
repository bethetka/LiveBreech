package net.bethetka.livebreech.cannon.loading;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import javax.annotation.Nullable;
import net.createmod.catnip.nbt.NBTProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.ArrayList;
import java.util.List;
import rbasamoyai.createbigcannons.cannon_loading.CBCModifiedContraptionRegistry;
import rbasamoyai.createbigcannons.cannon_loading.CanLoadBigCannon;
import rbasamoyai.createbigcannons.cannon_loading.CannonLoadingContraption;
import rbasamoyai.createbigcannons.cannon_loading.RamHeadBlock;
import rbasamoyai.createbigcannons.cannon_loading.WormHeadBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.equipment.manual_loading.RamRodItem;
import rbasamoyai.createbigcannons.equipment.manual_loading.WormItem;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonMunitionBlock;

/**
 * Handles cross-World and cross-SubLevel loading operations for:
 * - Create Cannon Loader / Pistons / Gantries / Pulleys (via ContraptionCollider, ContraptionRemix, CannonLoadingContraption)
 * - Hand Ram Rod and Worm across World/Parent-SubLevel <-> Child-Cannon-SubLevel boundaries
 */
public final class CrossLevelCannonLoading {

    private CrossLevelCannonLoading() {
    }

    /**
     * Disables Rapier voxel collisions for Create Big Cannons loading contraptions
     * ({@link CannonLoadingContraption} and pistons/gantries/pulleys carrying munitions or ram/worm heads).
     * Without this, when a Cannon Loader is mounted on the same physics SubLevel as the Cannon Mount
     * (rather than on the cannon SubLevel itself), Sable uploads its ram head, shells, and powder charges
     * as solid Rapier kinematic colliders that collide directly with the cannon SubLevel and push it around.
     */
    public static boolean shouldContraptionCollideInRapier(KinematicContraption kinematic, boolean originalShouldCollide) {
        if (!originalShouldCollide) {
            return false;
        }
        if (kinematic instanceof AbstractContraptionEntity entity) {
            Contraption contraption = entity.getContraption();
            if (contraption instanceof CannonLoadingContraption) {
                return false;
            }
            if (contraption != null && CBCModifiedContraptionRegistry.canLoadBigCannon(contraption)) {
                for (StructureBlockInfo info : contraption.getBlocks().values()) {
                    Block block = info.state().getBlock();
                    if (block instanceof BigCannonMunitionBlock
                            || block instanceof RamHeadBlock
                            || block instanceof WormHeadBlock) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @Nullable
    public static Direction inferLoaderDirection(Contraption contraption, Level level, BlockState blockState) {
        if (contraption instanceof CanLoadBigCannon loader) {
            Direction dir = loader.createbigcannons$getAssemblyMovementDirection(level);
            if (dir != null) {
                return dir;
            }
            dir = loader.createbigcannons$getOriginalForcedDirection(level);
            if (dir != null) {
                return dir;
            }
        }
        if (blockState != null && blockState.hasProperty(BlockStateProperties.FACING)) {
            return blockState.getValue(BlockStateProperties.FACING);
        }
        return null;
    }

    /**
     * Called when ContraptionCollider.isCollidingWithWorld encounters replaceable space (e.g. AIR)
     * in the World or Parent SubLevel: checks whether a Child Cannon SubLevel physically occupies
     * {@code colliderPos} and whether the moving block is allowed to enter that cannon block.
     *
     * @return true if allowed to pass (no collision), false if colliding (loader must stop).
     */
    public static boolean checkCrossSubLevelCanPass(
            Level level,
            Contraption contraption,
            BlockPos localPos,
            BlockPos colliderPos,
            Direction movementDirection,
            StructureBlockInfo blockInfo
    ) {
        if (!CBCModifiedContraptionRegistry.canLoadBigCannon(contraption)) {
            return true;
        }
        SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, colliderPos, movementDirection);
        if (target == null) {
            return true; // Empty space, no cannon SubLevel here
        }
        if (!target.aligned()) {
            return false; // Collide with unaligned cannon barrel/breech
        }
        boolean specialCollider = ((CanLoadBigCannon) contraption).createbigcannons$getCannonLoadingColliders().contains(localPos);
        if (specialCollider) {
            return false;
        }
        StructureBlockInfo alignedInfo = SableCannonSpatialLookup.alignBlockInfo(blockInfo, movementDirection, target.mappedDir());
        return target.cannonBE().cannonBehavior().canLoadBlock(alignedInfo);
    }

    /**
     * Loads a contraption block into an aligned Child Cannon SubLevel block during loader disassembly.
     */
    public static boolean tryCrossSubLevelPlacement(
            Contraption contraption,
            LevelAccessor levelAccessor,
            BlockPos worldOrParentPos,
            BlockState placedState
    ) {
        if (!(levelAccessor instanceof Level level) || !CBCModifiedContraptionRegistry.canLoadBigCannon(contraption) || contraption.entity == null) {
            return false;
        }
        BlockPos entityAnchor = BlockPos.containing(contraption.entity.getAnchorVec().add(0.5d, 0.5d, 0.5d));
        BlockPos localPos = worldOrParentPos.subtract(entityAnchor);
        StructureBlockInfo blockInfo = contraption.getBlocks().get(localPos);
        if (blockInfo == null || blockInfo.state().isAir()) {
            return false;
        }

        Direction loaderDir = inferLoaderDirection(contraption, level, placedState);
        SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, worldOrParentPos, loaderDir);
        if (target == null || !target.aligned()) {
            return false;
        }

        StructureBlockInfo alignedInfo = SableCannonSpatialLookup.alignBlockInfo(blockInfo, loaderDir, target.mappedDir());
        if (target.cannonBE().cannonBehavior().tryLoadingBlock(alignedInfo)) {
            target.cannonBE().cannonBehavior().blockEntity.notifyUpdate();
            return true;
        }
        return false;
    }

    /**
     * Removes a previously loaded pole / head / munition from an aligned Child Cannon SubLevel block
     * when a World / Parent-SubLevel Cannon Loader re-assembles (e.g. to retract).
     */
    public static boolean tryCrossSubLevelRemoval(
            Contraption contraption,
            LevelAccessor levelAccessor,
            BlockPos worldOrParentPos,
            BlockState state
    ) {
        if (!(levelAccessor instanceof Level level) || !CBCModifiedContraptionRegistry.canLoadBigCannon(contraption)) {
            return false;
        }
        Direction loaderDir = inferLoaderDirection(contraption, level, state);
        SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, worldOrParentPos, loaderDir);
        if (target == null || !target.aligned()) {
            return false;
        }
        StructureBlockInfo contained = target.cannonBE().cannonBehavior().block();
        if (!contained.state().isAir()) {
            target.cannonBE().cannonBehavior().removeBlock();
            target.cannonBE().cannonBehavior().blockEntity.notifyUpdate();
            return true;
        }
        return false;
    }

    /**
     * Represents a single block slot along a RamRod / Worm line that may reside either
     * directly in the clicked Level/SubLevel OR inside an aligned Child Cannon SubLevel.
     */
    private record StepSlot(
            BlockPos worldOrSourcePos,
            @Nullable SableCannonSpatialLookup.CannonTarget crossTarget,
            Direction localPushDir
    ) {
        boolean isCrossCannon() {
            return this.crossTarget != null;
        }

        BlockPos effectivePos() {
            return this.crossTarget != null ? this.crossTarget.plotPos() : this.worldOrSourcePos;
        }

        @Nullable
        IBigCannonBlockEntity getCannonBE(Level level) {
            if (this.crossTarget != null) {
                return this.crossTarget.cannonBE();
            }
            return level.getBlockEntity(this.worldOrSourcePos) instanceof IBigCannonBlockEntity cbe ? cbe : null;
        }

        BlockState getEffectiveState(Level level) {
            if (this.crossTarget != null) {
                return this.crossTarget.cannonState();
            }
            return level.getBlockState(this.worldOrSourcePos);
        }
    }

    private static StepSlot resolveSlot(Level level, BlockPos pos, Direction pushDir) {
        BlockState directState = level.getBlockState(pos);
        if (directState.isAir()) {
            SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, pos, pushDir);
            if (target != null && target.aligned()) {
                return new StepSlot(pos, target, target.mappedDir());
            }
        }
        return new StepSlot(pos, null, pushDir);
    }

    /**
     * Cross-SubLevel fallback for RamRodItem.useOn when pushing munitions from World / Parent-SubLevel
     * directly into an aligned Child Cannon SubLevel (or pushing deeper inside it from outside).
     */
    public static InteractionResult tryCrossLevelRamRod(RamRodItem item, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos startPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        Direction pushDir = face.getOpposite();

        if (level.isClientSide) {
            return InteractionResult.PASS;
        }

        int maxCount = RamRodItem.getPushStrength();
        List<StepSlot> slots = new ArrayList<>();
        List<StructureBlockInfo> toPush = new ArrayList<>();
        boolean encounteredCrossCannon = false;

        for (int i = 0; i < maxCount + 1; ++i) {
            BlockPos pos1 = startPos.relative(pushDir, i);
            StepSlot slot = resolveSlot(level, pos1, pushDir);
            BlockState state1 = slot.getEffectiveState(level);
            if (state1.isAir()) {
                break;
            }
            if (slot.isCrossCannon()) {
                encounteredCrossCannon = true;
            }

            if (!isValidCrossLoadBlock(state1, level, slot.effectivePos(), slot.localPushDir())) {
                return InteractionResult.PASS;
            }

            IBigCannonBlockEntity cbe = slot.getCannonBE(level);
            if (cbe != null) {
                StructureBlockInfo info = cbe.cannonBehavior().block();
                if (info.state().isAir()) {
                    // Empty cannon slot ready to receive the preceding block!
                    break;
                }
                // Normalize into source pushDir frame so pushing across boundary re-aligns cleanly
                StructureBlockInfo normalized = SableCannonSpatialLookup.alignBlockInfo(info, slot.localPushDir(), pushDir);
                toPush.add(normalized);
                slots.add(slot);
            } else {
                BlockEntity be = level.getBlockEntity(pos1);
                CompoundTag tag = null;
                if (be != null) {
                    tag = be.saveWithFullMetadata(level.registryAccess());
                    tag.remove("x");
                    tag.remove("y");
                    tag.remove("z");
                }
                toPush.add(new StructureBlockInfo(BlockPos.ZERO, state1, tag));
                slots.add(slot);
            }
            if (toPush.size() > maxCount) {
                return InteractionResult.PASS;
            }
        }

        // Check destination slot right after the last pushed block
        if (toPush.isEmpty()) {
            return InteractionResult.PASS;
        }
        BlockPos destWorldPos = startPos.relative(pushDir, toPush.size());
        StepSlot destSlot = resolveSlot(level, destWorldPos, pushDir);
        if (destSlot.isCrossCannon()) {
            encounteredCrossCannon = true;
        }
        if (!encounteredCrossCannon) {
            // Pure same-level ramming: let vanilla RamRodItem handle it
            return InteractionResult.PASS;
        }

        // Validate destination can receive the leading block
        StructureBlockInfo leading = toPush.get(toPush.size() - 1);
        IBigCannonBlockEntity destCbe = destSlot.getCannonBE(level);
        if (destCbe != null) {
            StructureBlockInfo alignedLeading = SableCannonSpatialLookup.alignBlockInfo(leading, pushDir, destSlot.localPushDir());
            if (!destCbe.cannonBehavior().canLoadBlock(alignedLeading)) {
                return InteractionResult.FAIL;
            }
        } else if (!level.getBlockState(destWorldPos).isAir()) {
            return InteractionResult.FAIL;
        }

        // Perform the push back-to-front
        for (int i = toPush.size() - 1; i >= 0; --i) {
            StepSlot fromSlot = slots.get(i);
            IBigCannonBlockEntity fromCbe = fromSlot.getCannonBE(level);
            if (fromCbe != null) {
                fromCbe.cannonBehavior().removeBlock();
                fromCbe.cannonBehavior().blockEntity.notifyUpdate();
            } else {
                level.removeBlock(fromSlot.worldOrSourcePos(), false);
            }

            BlockPos targetWorldPos = startPos.relative(pushDir, i + 1);
            StepSlot targetSlot = resolveSlot(level, targetWorldPos, pushDir);
            StructureBlockInfo rawInfo = toPush.get(i);
            IBigCannonBlockEntity targetCbe = targetSlot.getCannonBE(level);

            if (targetCbe != null) {
                StructureBlockInfo alignedInfo = SableCannonSpatialLookup.alignBlockInfo(rawInfo, pushDir, targetSlot.localPushDir());
                targetCbe.cannonBehavior().tryLoadingBlock(alignedInfo);
                targetCbe.cannonBehavior().blockEntity.notifyUpdate();
            } else {
                level.setBlock(targetWorldPos, rawInfo.state(), Block.UPDATE_MOVE_BY_PISTON | Block.UPDATE_ALL);
                BlockEntity be2 = level.getBlockEntity(targetWorldPos);
                CompoundTag tag = rawInfo.nbt();
                if (be2 != null) {
                    tag = NBTProcessors.process(rawInfo.state(), be2, tag, false);
                }
                if (be2 != null && tag != null) {
                    tag.putInt("x", targetWorldPos.getX());
                    tag.putInt("y", targetWorldPos.getY());
                    tag.putInt("z", targetWorldPos.getZ());
                    be2.loadWithComponents(tag, level.registryAccess());
                }
            }
        }

        level.playSound(null, startPos, SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1, 1);
        player.causeFoodExhaustion(toPush.size() * CBCConfigs.server().cannons.loadingToolHungerConsumption.getF());
        player.getCooldowns().addCooldown(item, CBCConfigs.server().cannons.loadingToolCooldown.get());
        return InteractionResult.CONSUME;
    }

    private static boolean isValidCrossLoadBlock(BlockState state, Level level, BlockPos pos, Direction dir) {
        if (state.getBlock() instanceof BigCannonMunitionBlock munition) {
            return munition.canBeLoaded(state, dir.getAxis());
        }
        if (state.getBlock() instanceof BigCannonBlock cBlock) {
            return cBlock.getOpeningType(level, state, pos) == BigCannonEnd.OPEN
                    && cBlock.getFacing(state).getAxis() == dir.getAxis();
        }
        return false;
    }
}
