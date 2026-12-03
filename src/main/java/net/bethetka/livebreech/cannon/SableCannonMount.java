package net.bethetka.livebreech.cannon;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;

public interface SableCannonMount {

    @Nullable
    SableCannonAttachment lb$getSableCannon();

    void lb$setSableCannon(@Nullable SableCannonAttachment attachment);

    default boolean lb$hasSableCannon() {
        return this.lb$getSableCannon() != null;
    }

    BlockPos lb$getAssemblyPos();

    float lb$getTargetYaw();

    float lb$getTargetPitch();

    void lb$setTargetYaw(float yaw);

    void lb$setTargetPitch(float pitch);

    boolean lb$requiresHorizontalAxisMatch();

    @Nullable
    Direction lb$getMountHorizontalFacing();

    BlockEntity lb$asBlockEntity();

    ControlPitchContraption.Block lb$asController();

    @Nullable
    Level lb$getLevel();

    void lb$onCannonLost();

    void lb$setRunningState(boolean running);

    void lb$syncToClients();

    float lb$getMaxDepression();

    float lb$getMaxElevation();

    default Direction lb$getSableInitialOrientation() {
        SableCannonAttachment att = this.lb$getSableCannon();
        return att != null ? att.getInitialOrientation() : Direction.NORTH;
    }
}
