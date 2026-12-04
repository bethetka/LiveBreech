package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.SableCannonRuntime;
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
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlock;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountInterfaceBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import rbasamoyai.createbigcannons.index.CBCBlocks;

@Mixin(CannonMountBlockEntity.class)
public abstract class CannonMountBlockEntityMixin extends KineticBlockEntity implements SableCannonMount {

    @Shadow
    protected PitchOrientedContraptionEntity mountedContraption;
    @Shadow
    private boolean running;
    @Shadow
    protected float cannonYaw;
    @Shadow
    protected float cannonPitch;
    @Shadow
    private float prevYaw;
    @Shadow
    private float prevPitch;
    @Shadow
    private float clientYawDiff;
    @Shadow
    private float clientPitchDiff;
    @Shadow
    @Final
    protected CannonMountInterfaceBlockEntity pitchInterface;
    @Shadow
    @Final
    protected CannonMountInterfaceBlockEntity yawInterface;

    @Shadow
    public abstract float getAngularSpeed(float value, float clientDiff);

    @Unique
    @Nullable
    private SableCannonAttachment lb$sableCannon;

    protected CannonMountBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Override
    @Nullable
    public SableCannonAttachment lb$getSableCannon() {
        return this.lb$sableCannon;
    }

    @Override
    public void lb$setSableCannon(@Nullable SableCannonAttachment attachment) {
        this.lb$sableCannon = attachment;
    }

    @Override
    public BlockPos lb$getAssemblyPos() {
        Direction vertical = this.getBlockState().getValue(BlockStateProperties.VERTICAL_DIRECTION);
        return this.worldPosition.relative(vertical, -2);
    }

    @Override
    public float lb$getTargetYaw() {
        return this.cannonYaw;
    }

    @Override
    public float lb$getTargetPitch() {
        return this.cannonPitch;
    }

    @Override
    public void lb$setTargetYaw(float yaw) {
        this.cannonYaw = yaw;
        this.prevYaw = yaw;
    }

    @Override
    public void lb$setTargetPitch(float pitch) {
        this.cannonPitch = pitch;
        this.prevPitch = pitch;
    }

    @Override
    public boolean lb$requiresHorizontalAxisMatch() {
        return true;
    }

    @Override
    @Nullable
    public Direction lb$getMountHorizontalFacing() {
        return this.getBlockState().hasProperty(CannonMountBlock.HORIZONTAL_FACING)
                ? this.getBlockState().getValue(CannonMountBlock.HORIZONTAL_FACING)
                : null;
    }

    @Override
    public BlockEntity lb$asBlockEntity() {
        return this;
    }

    @Override
    public ControlPitchContraption.Block lb$asController() {
        return (ControlPitchContraption.Block) (Object) this;
    }

    @Override
    @Nullable
    public Level lb$getLevel() {
        return this.getLevel();
    }

    @Override
    public void lb$onCannonLost() {
        this.lb$sableCannon = null;
        this.running = false;
        this.sendData();
    }

    @Override
    public void lb$setRunningState(boolean running) {
        this.running = running;
    }

    @Override
    public void lb$syncToClients() {
        this.sendData();
    }

    @Override
    public float lb$getMaxDepression() {
        return SableCannonRuntime.getMaxDepression(this);
    }

    @Override
    public float lb$getMaxElevation() {
        return SableCannonRuntime.getMaxElevation(this);
    }

    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
    private void lb$assembleAsSable(CallbackInfo ci) throws AssemblyException {
        if (!CBCBlocks.CANNON_MOUNT.has(this.getBlockState())) {
            return;
        }
        if (this.level instanceof ServerLevel serverLevel) {
            if (SableCannonAssembly.tryAssemble(serverLevel, this)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "disassemble", at = @At("HEAD"), cancellable = true)
    private void lb$disassembleSable(CallbackInfo ci) {
        if (this.lb$sableCannon != null) {
            if (this.level instanceof ServerLevel serverLevel) {
                SableCannonAssembly.disassemble(serverLevel, this);
            } else {
                this.lb$sableCannon = null;
                this.running = false;
            }
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void lb$tickSableCannon(CallbackInfo ci) {
        if (this.lb$sableCannon == null) {
            return;
        }
        if (!this.running && !this.isVirtual()) {
            return;
        }

        if (this.level != null && this.level.isClientSide) {
            this.clientYawDiff *= 0.5f;
            this.clientPitchDiff *= 0.5f;
        }

        if (!this.lb$sableCannon.isHandleAutocannon()) {
            Direction dir = this.lb$sableCannon.getInitialOrientation();
            boolean flag1 = (dir.getAxisDirection() == Direction.AxisDirection.POSITIVE) == (dir.getAxis() == Direction.Axis.X);
            float sgn = flag1 ? 1.0f : -1.0f;

            float yawSpeed = this.getAngularSpeed(-this.yawInterface.getSpeed(), this.clientYawDiff);
            float pitchSpeed = this.getAngularSpeed(this.pitchInterface.getSpeed(), this.clientPitchDiff * sgn);

            double yawAngleLimit = this.yawInterface.getSequencedAngleLimit();
            if (yawAngleLimit >= 0) {
                yawSpeed = (float) Mth.clamp(yawSpeed, -yawAngleLimit, yawAngleLimit);
                this.yawInterface.setSequencedAngleLimit(Math.max(0, yawAngleLimit - Math.abs(yawSpeed)));
            }

            double pitchAngleLimit = this.pitchInterface.getSequencedAngleLimit();
            if (pitchAngleLimit >= 0) {
                pitchSpeed = (float) Mth.clamp(pitchSpeed, -pitchAngleLimit, pitchAngleLimit);
                this.pitchInterface.setSequencedAngleLimit(Math.max(0, pitchAngleLimit - Math.abs(pitchSpeed)));
            }

            float newYaw = this.cannonYaw + yawSpeed;
            float newPitch = this.cannonPitch + pitchSpeed * sgn;
            this.cannonYaw = newYaw % 360.0f;
            this.cannonPitch = Mth.clamp(newPitch % 360.0f, -this.lb$getMaxDepression(), this.lb$getMaxElevation());
        }

        if (this.level instanceof ServerLevel serverLevel) {
            SableCannonRuntime.tickMount(serverLevel, this);
        }
    }

    @Inject(method = "lazyTick", at = @At("TAIL"))
    private void lb$lazyTick(CallbackInfo ci) {
        if (this.running && this.lb$sableCannon != null) {
            this.sendData();
        }
    }

    @Inject(method = "onRedstoneUpdate", at = @At("TAIL"))
    private void lb$onRedstoneUpdate(boolean assemblyPowered, boolean prevAssemblyPowered, boolean firePowered, boolean prevFirePowered, int firePower, CallbackInfo ci) {
        if (this.running && this.lb$sableCannon != null && this.level instanceof ServerLevel serverLevel) {
            SableCannonRuntime.onRedstoneUpdate(serverLevel, this, firePowered != prevFirePowered, firePower);
        }
    }

    @Inject(method = "getContraptionDirection", at = @At("HEAD"), cancellable = true)
    private void lb$getContraptionDirection(CallbackInfoReturnable<Direction> cir) {
        if (this.lb$sableCannon != null) {
            cir.setReturnValue(this.lb$sableCannon.getInitialOrientation());
        }
    }

    @Inject(method = "getPitchOffset", at = @At("HEAD"), cancellable = true)
    private void lb$getPitchOffset(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (this.lb$sableCannon == null) {
            return;
        }
        Direction facing = this.lb$sableCannon.getInitialOrientation();
        float downSgn = facing == Direction.DOWN ? -1.0f : 1.0f;
        boolean flag = (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE) == (facing.getAxis() == Direction.Axis.X);
        float horizSgn = flag ? 1.0f : -1.0f;

        if (this.isVirtual()) {
            cir.setReturnValue(Mth.lerp(partialTicks + 0.5f, this.prevPitch, this.cannonPitch) * downSgn);
            return;
        }
        if (this.lb$sableCannon.isHandleAutocannon()) {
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
        float d = -this.lb$getMaxDepression();
        float e = this.lb$getMaxElevation();
        if (this.cannonPitch <= d) {
            pitchOffs = d;
        } else if (e <= this.cannonPitch) {
            pitchOffs = e;
        } else {
            pitchOffs = Mth.clamp(pitchOffs % 360.0f, d, e);
        }
        cir.setReturnValue(pitchOffs * downSgn);
    }

    @Inject(method = "getYawOffset", at = @At("HEAD"), cancellable = true)
    private void lb$getYawOffset(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (this.lb$sableCannon == null) {
            return;
        }
        if (this.isVirtual()) {
            cir.setReturnValue(Mth.lerp(partialTicks + 0.5f, this.prevYaw, this.cannonYaw));
            return;
        }
        if (this.lb$sableCannon.isHandleAutocannon()) {
            float diff = AngleHelper.getShortestAngleDiff(this.prevYaw, this.cannonYaw);
            cir.setReturnValue(this.prevYaw + diff * partialTicks);
            return;
        }
        if (!this.running) {
            partialTicks = 0;
        }
        float aSpeed = this.getAngularSpeed(-this.yawInterface.getSpeed(), this.clientYawDiff);
        double yawLimit = this.yawInterface.getSequencedAngleLimit();
        if (yawLimit >= 0) {
            aSpeed = (float) Mth.clamp(aSpeed, -yawLimit, yawLimit);
        }
        cir.setReturnValue(Mth.lerp(partialTicks, this.cannonYaw, this.cannonYaw + aSpeed));
    }

    @Inject(method = "calculateCannonStressApplied", at = @At("HEAD"), cancellable = true)
    private void lb$calculateCannonStressApplied(CallbackInfoReturnable<Float> cir) {
        if (this.running && this.lb$sableCannon != null) {
            cir.setReturnValue(this.lb$sableCannon.getWeightForStress());
        }
    }

    @Inject(method = "getInteractionLocation", at = @At("HEAD"), cancellable = true)
    private void lb$getInteractionLocation(CallbackInfoReturnable<Vec3> cir) {
        if (this.lb$sableCannon != null) {
            cir.setReturnValue(SableCannonRuntime.getInteractionLocation(this));
        }
    }

    @Inject(method = "getItemHandler", at = @At("HEAD"), cancellable = true)
    private void lb$getItemHandler(Direction side, CallbackInfoReturnable<IItemHandler> cir) {
        if (this.lb$sableCannon != null) {
            cir.setReturnValue(SableCannonRuntime.getItemHandler(this, side));
        }
    }

    @Inject(method = "addToGoggleTooltip", at = @At("HEAD"), cancellable = true)
    private void lb$addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking, CallbackInfoReturnable<Boolean> cir) {
        if (this.lb$sableCannon != null) {
            SableCannonRuntime.addGoggleTooltip(tooltip, this);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void lb$writeSableCannon(CompoundTag tag, HolderLookup.Provider registry, boolean clientPacket, CallbackInfo ci) {
        if (this.lb$sableCannon != null) {
            tag.put(SableCannonAttachment.NBT_KEY, this.lb$sableCannon.write(registry, clientPacket));
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void lb$readSableCannon(CompoundTag tag, HolderLookup.Provider registry, boolean clientPacket, CallbackInfo ci) {
        if (tag.contains(SableCannonAttachment.NBT_KEY)) {
            SableCannonAttachment loaded = SableCannonAttachment.read(tag.getCompound(SableCannonAttachment.NBT_KEY), registry);
            if (loaded != null) {
                if (this.lb$sableCannon != null && this.lb$sableCannon.getSubLevelId().equals(loaded.getSubLevelId())) {
                    // Preserve active server physics constraint & manual seat across reads
                    loaded.setConstraint(this.lb$sableCannon.getConstraint());
                    loaded.setActiveConstraintParentId(this.lb$sableCannon.getActiveConstraintParentId());
                    loaded.setParentSubLevelId(this.lb$sableCannon.getParentSubLevelId());
                    loaded.setSeatEntityUuid(this.lb$sableCannon.getSeatEntityUuid());
                } else if (this.lb$sableCannon != null) {
                    this.lb$sableCannon.releaseConstraint();
                }
                this.lb$sableCannon = loaded;
                if (!clientPacket && this.level instanceof ServerLevel serverLevel) {
                    SableCannonRegistry.register(serverLevel, loaded.getSubLevelId(), this);
                }
                if (clientPacket && this.running) {
                    this.clientYawDiff = AngleHelper.getShortestAngleDiff(this.prevYaw, this.cannonYaw);
                    this.clientPitchDiff = AngleHelper.getShortestAngleDiff(this.prevPitch, this.cannonPitch);
                    this.prevYaw = this.cannonYaw;
                    this.prevPitch = this.cannonPitch;
                }
            }
        } else if (this.lb$sableCannon != null) {
            if (!clientPacket && this.level instanceof ServerLevel serverLevel) {
                SableCannonRegistry.unregister(serverLevel, this.lb$sableCannon.getSubLevelId());
            }
            this.lb$sableCannon.releaseConstraint();
            this.lb$sableCannon = null;
        }
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void lb$onRemove(CallbackInfo ci) {
        if (this.lb$sableCannon != null && this.level instanceof ServerLevel serverLevel) {
            SableCannonAssembly.disassemble(serverLevel, this);
        }
    }
}
