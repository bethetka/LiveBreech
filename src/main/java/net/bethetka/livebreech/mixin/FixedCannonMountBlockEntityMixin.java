package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.SableCannonRuntime;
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
    private SableCannonAttachment lb$sableCannon;

    protected FixedCannonMountBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
        Direction facing = this.getBlockState().getValue(BlockStateProperties.FACING);
        return this.worldPosition.relative(facing);
    }

    @Override
    public float lb$getTargetYaw() {
        float yawAdjust = this.yawSlot == null ? 0.0f : this.yawSlot.getValue();
        return this.cannonYaw + yawAdjust;
    }

    @Override
    public float lb$getTargetPitch() {
        float pitchAdjust = this.pitchSlot == null ? 0.0f : this.pitchSlot.getValue();
        return this.cannonPitch + pitchAdjust;
    }

    @Override
    public void lb$setTargetYaw(float yaw) {
        this.cannonYaw = yaw;
    }

    @Override
    public void lb$setTargetPitch(float pitch) {
        this.cannonPitch = pitch;
    }

    @Override
    public boolean lb$requiresHorizontalAxisMatch() {
        return false;
    }

    @Override
    @Nullable
    public Direction lb$getMountHorizontalFacing() {
        return null;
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
        if (this.lb$sableCannon != null && this.running && this.level instanceof ServerLevel serverLevel) {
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
