package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.loading.CrossLevelCannonLoading;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import com.simibubi.create.content.contraptions.TranslatingContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ContraptionCollider.class, priority = 1200)
public abstract class ContraptionColliderMixin {

    @ModifyExpressionValue(
            method = "isCollidingWithWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;canBeReplaced()Z")
    )
    private static boolean lb$checkCrossSubLevelCannonCollision(
            boolean original,
            Level level,
            TranslatingContraption contraption,
            BlockPos anchor,
            Direction movementDirection,
            @Local(ordinal = 1) BlockPos pos,
            @Local(ordinal = 2) BlockPos colliderPos,
            @Local BlockState collidedState,
            @Local StructureBlockInfo blockInfo
    ) {
        if (!original) {
            return false;
        }
        return CrossLevelCannonLoading.checkCrossSubLevelCanPass(
                level, contraption, pos, colliderPos, movementDirection, blockInfo
        );
    }
}
