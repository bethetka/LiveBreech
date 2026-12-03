package com.cannontosable.mixin.compat;

import com.cannontosable.cannon.SableCannonAssembly;
import com.cannontosable.cannon.SableCannonAttachment;
import com.cannontosable.cannon.SableCannonMount;
import com.cannontosable.cannon.SableCannonRuntime;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountBlock;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountBlockEntity;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountInterfaceBlockEntity;

@Mixin(value = CompactCannonMountBlockEntity.class, priority = 1500)
public abstract class CompactCannonMountBlockEntityMixin extends KineticBlockEntity implements SableCannonMount {

    @Shadow
    private boolean running;
    @Shadow
    private float cannonYaw;
    @Shadow
    private float cannonPitch;
    @Shadow
    private float prevYaw;
    @Shadow
    private float prevPitch;
    @Shadow
    private float clientPitchDiff;
    @Shadow
    @Final
    protected CompactCannonMountInterfaceBlockEntity pitchInterface;

    @Shadow
    public abstract float getAngularSpeed(float value, float clientDiff);

    @Unique
    @Nullable
    private SableCannonAttachment cts$sableCannon;

    protected CompactCannonMountBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Override
    @Nullable
    public SableCannonAttachment cts$getSableCannon() {
        return this.cts$sableCannon;
    }

    @Override
    public void cts$setSableCannon(@Nullable SableCannonAttachment attachment) {
        this.cts$sableCannon = attachment;
    }

    @Override
    public BlockPos cts$getAssemblyPos() {
        Direction horizontal = this.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        return this.worldPosition.relative(horizontal.getClockWise(), 1);
    }

    @Override
    public float cts$getTargetYaw() {
        return this.cannonYaw;
    }

    @Override
    public float cts$getTargetPitch() {
        return this.cannonPitch;
    }

    @Override
    public void cts$setTargetYaw(float yaw) {
        this.cannonYaw = yaw;
        this.prevYaw = yaw;
    }

    @Override
    public void cts$setTargetPitch(float pitch) {
        this.cannonPitch = pitch;
        this.prevPitch = pitch;
    }

    @Override
    public boolean cts$requiresHorizontalAxisMatch() {
        return true;
    }

    @Override
    @Nullable
    public Direction cts$getMountHorizontalFacing() {
        return this.getBlockState().hasProperty(CompactCannonMountBlock.HORIZONTAL_FACING)
                ? this.getBlockState().getValue(CompactCannonMountBlock.HORIZONTAL_FACING)
                : null;
    }

    @Override
    public BlockEntity cts$asBlockEntity() {
        return this;
    }

    @Override
    public ControlPitchContraption.Block cts$asController() {
        return (ControlPitchContraption.Block) (Object) this;
    }

    @Override
    @Nullable
    public Level cts$getLevel() {
        return this.getLevel();
    }

    @Override
    public void cts$onCannonLost() {
        this.cts$sableCannon = null;
        this.running = false;
        this.sendData();
    }

    @Override
    public void cts$setRunningState(boolean running) {
        this.running = running;
    }

    @Override
    public void cts$syncToClients() {
        this.sendData();
    }

    @Override
    public float cts$getMaxDepression() {
        return SableCannonRuntime.getMaxDepression(this);
    }

    @Override
    public float cts$getMaxElevation() {
        return SableCannonRuntime.getMaxElevation(this);
    }

    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
    private void cts$assembleAsSable(CallbackInfo ci) throws AssemblyException {
        if (this.level instanceof ServerLevel serverLevel) {
            if (SableCannonAssembly.tryAssemble(serverLevel, this)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "disassemble", at = @At("HEAD"), cancellable = true)
    private void cts$disassembleSable(CallbackInfo ci) {
        if (this.cts$sableCannon != null) {
            if (this.level instanceof ServerLevel serverLevel) {
                SableCannonAssembly.disassemble(serverLevel, this);
            } else {
                this.cts$sableCannon = null;
                this.running = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cts$tickSableCannon(CallbackInfo ci) {
        if (this.cts$sableCannon == null) {
            return;
        }
        if (!this.running && !this.isVirtual()) {
            return;
        }

        if (this.level != null && this.level.isClientSide) {
            this.clientPitchDiff *= 0.5f;
        }

        if (!this.cts$sableCannon.isHandleAutocannon()) {
            Direction dir = this.cts$sableCannon.getInitialOrientation();
            boolean flag1 = (dir.getAxisDirection() == Direction.AxisDirection.POSITIVE) == (dir.getAxis() == Direction.Axis.X);
            float sgn = flag1 ? 1.0f : -1.0f;

            float pitchSpeed = this.getAngularSpeed(this.pitchInterface.getSpeed(), this.clientPitchDiff * sgn);
            double pitchAngleLimit = this.pitchInterface.getSequencedAngleLimit();
            if (pitchAngleLimit >= 0) {
                pitchSpeed = (float) Mth.clamp(pitchSpeed, -pitchAngleLimit, pitchAngleLimit);
                this.pitchInterface.setSequencedAngleLimit(Math.max(0, pitchAngleLimit - Math.abs(pitchSpeed)));
            }

            float newPitch = this.cannonPitch + pitchSpeed * sgn;
            this.cannonPitch = Mth.clamp(newPitch % 360.0f, -this.cts$getMaxDepression(), this.cts$getMaxElevation());
        }

        if (this.level instanceof ServerLevel serverLevel) {
            SableCannonRuntime.tickMount(serverLevel, this);
        }
    }

    @Inject(method = "lazyTick", at = @At("TAIL"))
    private void cts$lazyTick(CallbackInfo ci) {
        if (this.running && this.cts$sableCannon != null) {
            this.sendData();
        }
    }

    @Inject(method = "onRedstoneUpdate", at = @At("TAIL"))
    private void cts$onRedstoneUpdate(boolean assemblyPowered, boolean prevAssemblyPowered, boolean firePowered, boolean prevFirePowered, int firePower, CallbackInfo ci) {
        if (this.running && this.cts$sableCannon != null && this.level instanceof ServerLevel serverLevel) {
            SableCannonRuntime.onRedstoneUpdate(serverLevel, this, firePowered != prevFirePowered, firePower);
        }
    }

    @Inject(method = "getContraptionDirection", at = @At("HEAD"), cancellable = true)
    private void cts$getContraptionDirection(CallbackInfoReturnable<Direction> cir) {
        if (this.cts$sableCannon != null) {
            cir.setReturnValue(this.cts$sableCannon.getInitialOrientation());
        }
    }

    @Inject(method = "getPitchOffset", at = @At("HEAD"), cancellable = true)
    private void cts$getPitchOffset(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (this.cts$sableCannon == null) {
            return;
        }
        Direction facing = this.cts$sableCannon.getInitialOrientation();
        float downSgn = facing == Direction.DOWN ? -1.0f : 1.0f;
        boolean flag = (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE) == (facing.getAxis() == Direction.Axis.X);
        float horizSgn = flag ? 1.0f : -1.0f;

        if (this.isVirtual()) {
            cir.setReturnValue(Mth.lerp(partialTicks + 0.5f, this.prevPitch, this.cannonPitch) * downSgn);
            return;
        }
        if (this.cts$sableCannon.isHandleAutocannon()) {
            cir.setReturnValue(Mth.lerp(partialTicks, this.prevPitch, this.cannonPitch) * downSgn);
            return;
        }
        if (!this.running) {
            partialTicks = 0;
        }
        float aSpeed = this.getAngularSpeed(this.pitchInterface.getSpeed(), this.clientPitchDiff * horizSgn);
        double pitchLimit = this.pitchInterface.getSequencedAngleLimit();
        if (pitchLimit >= 0) {
            aSpeed = (float) Mth.clamp(aSpeed, -pitchLimit, pitchLimit);
        }
        float pitchOffs = Mth.lerp(partialTicks, this.cannonPitch, this.cannonPitch + aSpeed * horizSgn);
        float d = -this.cts$getMaxDepression();
        float e = this.cts$getMaxElevation();
        if (this.cannonPitch <= d) {
            pitchOffs = d;
        } else if (e <= this.cannonPitch) {
            pitchOffs = e;
        } else {
            pitchOffs = Mth.clamp(pitchOffs % 360.0f, d, e);
        }
        cir.setReturnValue(pitchOffs * downSgn);
    }

    @Inject(method = "calculateCannonStressApplied", at = @At("HEAD"), cancellable = true)
    private void cts$calculateCannonStressApplied(CallbackInfoReturnable<Float> cir) {
        if (this.running && this.cts$sableCannon != null) {
            cir.setReturnValue(this.cts$sableCannon.getWeightForStress());
        }
    }

    @Inject(method = "getInteractionLocation", at = @At("HEAD"), cancellable = true)
    private void cts$getInteractionLocation(CallbackInfoReturnable<Vec3> cir) {
        if (this.cts$sableCannon != null) {
            cir.setReturnValue(SableCannonRuntime.getInteractionLocation(this));
        }
    }

    @Inject(method = "getItemHandler", at = @At("HEAD"), cancellable = true, require = 0)
    private void cts$getItemHandler(Direction side, CallbackInfoReturnable<IItemHandler> cir) {
        if (this.cts$sableCannon != null) {
            cir.setReturnValue(SableCannonRuntime.getItemHandler(this, side));
        }
    }

    @Inject(method = "addToGoggleTooltip", at = @At("HEAD"), cancellable = true)
    private void cts$addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking, CallbackInfoReturnable<Boolean> cir) {
        if (this.cts$sableCannon != null) {
            SableCannonRuntime.addGoggleTooltip(tooltip, this);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void cts$writeSableCannon(CompoundTag tag, HolderLookup.Provider registry, boolean clientPacket, CallbackInfo ci) {
        if (this.cts$sableCannon != null) {
            tag.put(SableCannonAttachment.NBT_KEY, this.cts$sableCannon.write(registry, clientPacket));
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cts$readSableCannon(CompoundTag tag, HolderLookup.Provider registry, boolean clientPacket, CallbackInfo ci) {
        if (tag.contains(SableCannonAttachment.NBT_KEY)) {
            SableCannonAttachment loaded = SableCannonAttachment.read(tag.getCompound(SableCannonAttachment.NBT_KEY), registry);
            if (loaded != null) {
                if (this.cts$sableCannon != null && this.cts$sableCannon.getSubLevelId().equals(loaded.getSubLevelId())) {
                    loaded.setConstraint(this.cts$sableCannon.getConstraint());
                    loaded.setParentSubLevelId(this.cts$sableCannon.getParentSubLevelId());
                    loaded.setSeatEntityUuid(this.cts$sableCannon.getSeatEntityUuid());
                } else if (this.cts$sableCannon != null) {
                    this.cts$sableCannon.releaseConstraint();
                }
                this.cts$sableCannon = loaded;
                if (clientPacket && this.running) {
                    this.clientPitchDiff = AngleHelper.getShortestAngleDiff(this.prevPitch, this.cannonPitch);
                    this.prevPitch = this.cannonPitch;
                }
            }
        } else if (this.cts$sableCannon != null) {
            this.cts$sableCannon.releaseConstraint();
            this.cts$sableCannon = null;
        }
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void cts$onRemove(CallbackInfo ci) {
        if (this.cts$sableCannon != null && this.level instanceof ServerLevel serverLevel) {
            SableCannonAssembly.disassemble(serverLevel, this);
        }
    }
}
