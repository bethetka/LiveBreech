package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.loading.SableCannonSpatialLookup;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import rbasamoyai.createbigcannons.base.PoleContraption;
import rbasamoyai.createbigcannons.cannon_loading.CannonLoadingContraption;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBehavior;

/**
 * Allows a CannonLoader living in the main World or on a Parent SubLevel to see, push into,
 * and retract poles/heads/munitions from an aligned Big Cannon inside a Child Sable SubLevel.
 */
@Mixin(CannonLoadingContraption.class)
public abstract class CannonLoadingContraptionMixin extends PoleContraption {

    @WrapOperation(
            method = {"collectExtensions", "moveBlock", "addToInitialFrontier"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;")
    )
    private BlockState lb$crossSubLevelGetBlockState(Level level, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(level, pos);
        if (state.isAir() && this.orientation != null) {
            SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, pos, this.orientation);
            if (target != null && target.aligned()) {
                return SableCannonSpatialLookup.alignState(target.cannonState(), target.mappedDir(), this.orientation);
            }
        }
        return state;
    }

    @WrapOperation(
            method = {"collectExtensions", "moveBlock", "addToInitialFrontier"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;")
    )
    private BlockEntity lb$crossSubLevelGetBlockEntity(Level level, BlockPos pos, Operation<BlockEntity> original) {
        BlockEntity be = original.call(level, pos);
        if (be == null && this.orientation != null) {
            SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, pos, this.orientation);
            if (target != null && target.aligned() && target.cannonBE() instanceof BlockEntity cannonBE) {
                return cannonBE;
            }
        }
        return be;
    }

    @WrapOperation(
            method = "isValidCannonBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;")
    )
    private BlockEntity lb$crossSubLevelGetBlockEntityAccessor(LevelAccessor levelAccessor, BlockPos pos, Operation<BlockEntity> original) {
        BlockEntity be = original.call(levelAccessor, pos);
        if (be == null && levelAccessor instanceof Level level && this.orientation != null) {
            SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, pos, this.orientation);
            if (target != null && target.aligned() && target.cannonBE() instanceof BlockEntity cannonBE) {
                return cannonBE;
            }
        }
        return be;
    }

    @WrapOperation(
            method = {"collectExtensions", "moveBlock", "addToInitialFrontier"},
            at = @At(value = "INVOKE", target = "Lrbasamoyai/createbigcannons/cannons/big_cannons/BigCannonBehavior;block()Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;")
    )
    private StructureBlockInfo lb$alignContainedMunitionForLoader(BigCannonBehavior behavior, Operation<StructureBlockInfo> original) {
        StructureBlockInfo info = original.call(behavior);
        if (info == null || info.state().isAir() || this.orientation == null) {
            return info;
        }
        BlockEntity be = behavior.blockEntity;
        if (be != null && be.getLevel() != null) {
            BlockState hostState = be.getBlockState();
            if (hostState.getBlock() instanceof rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock cBlock) {
                Direction hostFacing = cBlock.getFacing(hostState);
                if (hostFacing.getAxis() != this.orientation.getAxis()) {
                    return SableCannonSpatialLookup.alignBlockInfo(info, hostFacing, this.orientation);
                }
            }
        }
        return info;
    }

    @ModifyVariable(method = "addBlock", at = @At("HEAD"), argsOnly = true)
    private Pair<StructureBlockInfo, BlockEntity> lb$crossSubLevelAddBlock(
            Pair<StructureBlockInfo, BlockEntity> pair,
            Level level,
            BlockPos pos
    ) {
        if (pair != null && pair.getRight() == null && pair.getLeft().state().isAir() && this.orientation != null) {
            SableCannonSpatialLookup.CannonTarget target = SableCannonSpatialLookup.findCannonAt(level, pos, this.orientation);
            if (target != null && target.aligned() && target.cannonBE() instanceof BlockEntity cannonBE) {
                StructureBlockInfo contained = target.cannonBE().cannonBehavior().block();
                if (!contained.state().isAir()) {
                    StructureBlockInfo aligned = SableCannonSpatialLookup.alignBlockInfo(contained, target.mappedDir(), this.orientation);
                    BlockEntity innerBE = null;
                    if (aligned.nbt() != null) {
                        var tag = aligned.nbt().copy();
                        tag.putInt("x", pos.getX());
                        tag.putInt("y", pos.getY());
                        tag.putInt("z", pos.getZ());
                        innerBE = BlockEntity.loadStatic(pos, aligned.state(), tag, level.registryAccess());
                    }
                    return Pair.of(aligned, innerBE);
                }
            }
        }
        return pair;
    }
}
