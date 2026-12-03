package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.entity.SableAutocannonSeatEntity;
import java.util.concurrent.Executor;
import net.minecraft.network.PacketListener;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.network.ServerboundFiringActionPacket;

@Mixin(ServerboundFiringActionPacket.class)
public abstract class ServerboundFiringActionPacketMixin {

    @Inject(method = "handle", at = @At("TAIL"))
    private void lb$fireSableAutocannonSeat(Executor exec, PacketListener listener, Player player, CallbackInfo ci) {
        if (player != null && player.getRootVehicle() instanceof SableAutocannonSeatEntity seat) {
            seat.tryFiringShot();
        }
    }
}
