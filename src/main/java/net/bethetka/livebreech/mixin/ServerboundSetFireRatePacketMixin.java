package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.entity.SableAutocannonSeatEntity;
import java.util.concurrent.Executor;
import net.minecraft.network.PacketListener;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.network.ServerboundSetFireRatePacket;

@Mixin(ServerboundSetFireRatePacket.class)
public abstract class ServerboundSetFireRatePacketMixin {

    @Shadow
    @Final
    private int fireRateAdjustment;

    @Inject(method = "handle", at = @At("TAIL"))
    private void lb$adjustSableAutocannonFireRate(Executor exec, PacketListener listener, Player player, CallbackInfo ci) {
        if (this.fireRateAdjustment != 0 && player != null && player.getRootVehicle() instanceof SableAutocannonSeatEntity seat) {
            seat.adjustFireRate(this.fireRateAdjustment);
        }
    }
}
