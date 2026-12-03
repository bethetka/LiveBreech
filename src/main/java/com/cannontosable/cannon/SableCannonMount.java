package com.cannontosable.cannon;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;

public interface SableCannonMount {

    @Nullable
    SableCannonAttachment cts$getSableCannon();

    void cts$setSableCannon(@Nullable SableCannonAttachment attachment);

    default boolean cts$hasSableCannon() {
        return this.cts$getSableCannon() != null;
    }

    BlockPos cts$getAssemblyPos();

    float cts$getTargetYaw();

    float cts$getTargetPitch();

    void cts$setTargetYaw(float yaw);

    void cts$setTargetPitch(float pitch);

    boolean cts$requiresHorizontalAxisMatch();

    @Nullable
    Direction cts$getMountHorizontalFacing();

    BlockEntity cts$asBlockEntity();

    ControlPitchContraption.Block cts$asController();

    @Nullable
    Level cts$getLevel();

    void cts$onCannonLost();

    void cts$setRunningState(boolean running);

    void cts$syncToClients();

    float cts$getMaxDepression();

    float cts$getMaxElevation();

    default Direction cts$getSableInitialOrientation() {
        SableCannonAttachment att = this.cts$getSableCannon();
        return att != null ? att.getInitialOrientation() : Direction.NORTH;
    }
}
