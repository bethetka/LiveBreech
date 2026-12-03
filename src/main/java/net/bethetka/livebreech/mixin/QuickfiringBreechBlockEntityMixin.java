package net.bethetka.livebreech.mixin;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;

@Mixin(QuickfiringBreechBlockEntity.class)
public abstract class QuickfiringBreechBlockEntityMixin extends SmartBlockEntity {

    @Shadow
    public abstract void tickAnimation();

    protected QuickfiringBreechBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;tick()V",
                    shift = At.Shift.AFTER
            ),
            cancellable = true
    )
    private void lb$tickAnimationOnSubLevel(CallbackInfo ci) {
        if (this.level != null && Sable.HELPER.getContaining(this) != null) {
            this.tickAnimation();
            ci.cancel();
        }
    }
}
