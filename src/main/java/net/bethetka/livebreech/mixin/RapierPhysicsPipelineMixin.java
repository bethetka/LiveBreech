package net.bethetka.livebreech.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import net.bethetka.livebreech.cannon.loading.CrossLevelCannonLoading;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
public abstract class RapierPhysicsPipelineMixin {

    @WrapOperation(
            method = "add(Ldev/ryanhcode/sable/api/sublevel/KinematicContraption;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ryanhcode/sable/api/sublevel/KinematicContraption;sable$shouldCollide()Z"
            )
    )
    private boolean lb$disableCannonLoaderRapierCollision(KinematicContraption contraption, Operation<Boolean> original) {
        boolean shouldCollide = original.call(contraption);
        return CrossLevelCannonLoading.shouldContraptionCollideInRapier(contraption, shouldCollide);
    }
}
