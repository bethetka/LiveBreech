package net.bethetka.livebreech.mixin;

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
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.ExtendsCannonMount;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.CannonMountPoint;

@Mixin(CannonMountPoint.class)
public abstract class CannonMountPointMixin extends AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint {

    protected CannonMountPointMixin(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
    }

    @Inject(method = "getInteractionPositionVector", at = @At("HEAD"), cancellable = true)
    private void lb$getInteractionPositionVector(CallbackInfoReturnable<Vec3> cir) {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        BlockEntity be = level.getBlockEntity(this.pos);
        SableCannonMount mount = null;
        if (be instanceof ExtendsCannonMount extendsMount) {
            CannonMountBlockEntity cm = extendsMount.getCannonMount();
            if (cm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
                mount = sm;
            }
        } else if (be instanceof FixedCannonMountBlockEntity fm && fm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
            mount = sm;
        }
        if (mount != null) {
            cir.setReturnValue(SableCannonRuntime.getInteractionLocation(mount));
        }
    }

    @Inject(method = "insert", at = @At("HEAD"), cancellable = true)
    private void lb$insert(ArmBlockEntity arm, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        BlockEntity targetBE = level.getBlockEntity(this.pos);
        SableCannonMount mount = null;
        if (targetBE instanceof ExtendsCannonMount extendsMount) {
            CannonMountBlockEntity cm = extendsMount.getCannonMount();
            if (cm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
                mount = sm;
            }
        } else if (targetBE instanceof FixedCannonMountBlockEntity fm && fm instanceof SableCannonMount sm && sm.lb$hasSableCannon()) {
            mount = sm;
        }
        if (mount != null) {
            cir.setReturnValue(SableCannonArmLoading.insert(level, mount, stack, simulate));
        }
    }
}
