package net.bethetka.livebreech.mixin.compat;

import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRuntime;
import net.bethetka.livebreech.cannon.reloading.SableCannonArmLoading;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountBlockEntity;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountPoint;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.ExtendsCompactCannonMount;

@Mixin(value = CompactCannonMountPoint.class, priority = 1500)
public abstract class CompactCannonMountPointMixin extends AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint {

    protected CompactCannonMountPointMixin(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
    }

    @Inject(method = "getInteractionPositionVector", at = @At("HEAD"), cancellable = true)
    private void lb$getInteractionPositionVector(CallbackInfoReturnable<Vec3> cir) {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        BlockEntity be = level.getBlockEntity(this.pos);
        if (be instanceof ExtendsCompactCannonMount extendsMount) {
            CompactCannonMountBlockEntity cm = extendsMount.getCannonMount();
            if (cm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
                cir.setReturnValue(SableCannonRuntime.getInteractionLocation(sm));
            }
        }
    }

    @Inject(method = "insert", at = @At("HEAD"), cancellable = true, require = 0)
    private void lb$insert(ArmBlockEntity arm, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        BlockEntity be = level.getBlockEntity(this.pos);
        if (be instanceof ExtendsCompactCannonMount extendsMount) {
            CompactCannonMountBlockEntity cm = extendsMount.getCannonMount();
            if (cm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
                cir.setReturnValue(SableCannonArmLoading.insert(level, sm, stack, simulate));
            }
        }
    }
}
