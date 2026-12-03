package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.loading.CrossLevelCannonLoading;
import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.remix.ContraptionRemix;

@Mixin(ContraptionRemix.class)
public abstract class ContraptionRemixMixin {

    @Inject(method = "customBlockPlacement", at = @At("RETURN"), cancellable = true)
    private static void lb$crossSubLevelPlacement(
            Contraption contraption,
            LevelAccessor levelAccessor,
            BlockPos pos,
            BlockState state,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            return;
        }
        if (CrossLevelCannonLoading.tryCrossSubLevelPlacement(contraption, levelAccessor, pos, state)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "customBlockRemoval", at = @At("RETURN"), cancellable = true)
    private static void lb$crossSubLevelRemoval(
            Contraption contraption,
            LevelAccessor levelAccessor,
            BlockPos pos,
            BlockState state,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            return;
        }
        if (CrossLevelCannonLoading.tryCrossSubLevelRemoval(contraption, levelAccessor, pos, state)) {
            cir.setReturnValue(true);
        }
    }
}
