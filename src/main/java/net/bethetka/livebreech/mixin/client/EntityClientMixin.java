package net.bethetka.livebreech.mixin.client;

import net.bethetka.livebreech.entity.SableAutocannonSeatEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Entity.class)
public abstract class EntityClientMixin {

    @WrapMethod(method = "turn")
    private void lb$turnOnSableAutocannonSeat(double yaw, double pitch, Operation<Void> original) {
        Entity self = (Entity) (Object) this;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getCameraEntity() == mc.player && self == mc.player && self.getVehicle() instanceof SableAutocannonSeatEntity seat) {
            if (seat.isFixedMount()) {
                return;
            }
            float crot = seat.getRotationCoefficient();
            float dxr = (float) pitch * crot;
            float dyr = (float) yaw * crot;
            self.setXRot(self.getXRot() + dxr);
            self.setYRot(self.getYRot() + dyr);

            Direction dir = seat.getInitialOrientation();
            boolean isHorizontal = dir.getAxis().isHorizontal();
            float minPitch = isHorizontal ? -seat.getMaxElevation() : -seat.getMaxDepression();
            float maxPitch = isHorizontal ? seat.getMaxDepression() : seat.getMaxElevation();
            self.setXRot(Mth.clamp(self.getXRot(), minPitch, maxPitch));
            self.xRotO = Mth.clamp(self.xRotO + dxr, minPitch, maxPitch);
            self.yRotO += dyr;
        } else {
            original.call(yaw, pitch);
        }
    }
}
