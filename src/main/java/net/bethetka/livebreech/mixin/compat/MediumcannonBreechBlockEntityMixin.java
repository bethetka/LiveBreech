package net.bethetka.livebreech.mixin.compat;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.MediumcannonBlockEntity;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.breech.MediumcannonBreechBlockEntity;

@Mixin(MediumcannonBreechBlockEntity.class)
public abstract class MediumcannonBreechBlockEntityMixin extends MediumcannonBlockEntity {

    @Shadow
    private void allTick() {
    }

    @Shadow
    public abstract void tickAnimation();

    protected MediumcannonBreechBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lriftyboi/cbcmodernwarfare/cannons/medium_cannon/MediumcannonBlockEntity;tick()V",
                    shift = At.Shift.AFTER
            ),
            cancellable = true
    )
    private void lb$tickAnimationOnSubLevel(CallbackInfo ci) {
        if (this.level != null && Sable.HELPER.getContaining(this) != null) {
            this.allTick();
            this.tickAnimation();
            ci.cancel();
        }
    }
}
