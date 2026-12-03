package com.cannontosable.mixin.client;

import com.cannontosable.entity.SableAutocannonSeatEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.CBCClientCommon;
import rbasamoyai.createbigcannons.multiloader.NetworkPlatform;
import rbasamoyai.createbigcannons.network.ServerboundSetFireRatePacket;

@Mixin(CBCClientCommon.class)
public abstract class CBCClientCommonMixin {

    @Inject(method = "onClientGameTick", at = @At("HEAD"))
    private static void cts$markHandsBusyOnSeat(Minecraft mc, CallbackInfo ci) {
        if (mc.player != null && mc.player.getVehicle() instanceof SableAutocannonSeatEntity) {
            ((LocalPlayerAccessor) mc.player).cts$setHandsBusy(true);
        }
    }

    @Inject(method = "isControllingCannon", at = @At("HEAD"), cancellable = true)
    private static void cts$isControllingSableCannon(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity.getVehicle() instanceof SableAutocannonSeatEntity) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onScrollMouse", at = @At("HEAD"), cancellable = true)
    private static void cts$scrollFireRateOnSeat(Minecraft mc, double delta, CallbackInfoReturnable<Boolean> cir) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (mc.player.getRootVehicle() instanceof SableAutocannonSeatEntity) {
            int adj = delta > 0 ? 1 : (delta < 0 ? -1 : 0);
            if (adj != 0) {
                ((LocalPlayerAccessor) mc.player).cts$setHandsBusy(true);
                NetworkPlatform.sendToServer(new ServerboundSetFireRatePacket(adj));
                cir.setReturnValue(true);
            }
        }
    }
}
