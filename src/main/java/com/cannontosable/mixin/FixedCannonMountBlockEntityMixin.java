package com.cannontosable.mixin;

import com.cannontosable.cannon.SableCannonAssembly;
import com.cannontosable.cannon.SableCannonAttachment;
import com.cannontosable.cannon.SableCannonMount;
import com.cannontosable.cannon.SableCannonRuntime;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlockEntity;
import rbasamoyai.createbigcannons.index.CBCBlocks;

@Mixin(FixedCannonMountBlockEntity.class)
public abstract class FixedCannonMountBlockEntityMixin extends SmartBlockEntity implements SableCannonMount {

    @Shadow
    private boolean running;
    @Shadow
    private float cannonYaw;
    @Shadow
    private float cannonPitch;
    @Shadow
    private FixedCannonMountBlockEntity.FixedCannonMountScrollValueBehaviour pitchSlot;
    @Shadow
    private FixedCannonMountBlockEntity.FixedCannonMountScrollValueBehaviour yawSlot;

    @Unique
    @Nullable
    private SableCannonAttachment cts$sableCannon;

    protected FixedCannonMountBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
        Direction facing = this.getBlockState().getValue(BlockStateProperties.FACING);
        return this.worldPosition.relative(facing);
    }

    @Override
    public float cts$getTargetYaw() {
        float yawAdjust = this.yawSlot == null ? 0.0f : this.yawSlot.getValue();
        return this.cannonYaw + yawAdjust;
    }

    @Override
    public float cts$getTargetPitch() {
        float pitchAdjust = this.pitchSlot == null ? 0.0f : this.pitchSlot.getValue();
        return this.cannonPitch + pitchAdjust;
    }

    @Override
    public void cts$setTargetYaw(float yaw) {
        this.cannonYaw = yaw;
    }

    @Override
    public void cts$setTargetPitch(float pitch) {
        this.cannonPitch = pitch;
    }

    @Override
    public boolean cts$requiresHorizontalAxisMatch() {
        return false;
    }

    @Override
    @Nullable
    public Direction cts$getMountHorizontalFacing() {
        return null;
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
        if (!CBCBlocks.FIXED_CANNON_MOUNT.has(this.getBlockState())) {
            return;
        }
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
        if (this.cts$sableCannon != null && this.running && this.level instanceof ServerLevel serverLevel) {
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

    @Inject(method = "getInteractionLocation", at = @At("HEAD"), cancellable = true)
    private void cts$getInteractionLocation(CallbackInfoReturnable<Vec3> cir) {
        if (this.cts$sableCannon != null) {
            cir.setReturnValue(SableCannonRuntime.getInteractionLocation(this));
        }
    }

    @Inject(method = "getItemHandler", at = @At("HEAD"), cancellable = true)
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
