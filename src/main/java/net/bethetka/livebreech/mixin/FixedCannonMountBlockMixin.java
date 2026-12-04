package net.bethetka.livebreech.mixin;

import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlock;

@Mixin(FixedCannonMountBlock.class)
public abstract class FixedCannonMountBlockMixin implements BlockSubLevelAssemblyListener {

    @Override
    public void afterMove(ServerLevel originLevel, ServerLevel resultingLevel, BlockState newState, BlockPos oldPos, BlockPos newPos) {
        SableCannonAssembly.onMountMovedBySubLevelAssembly(originLevel, resultingLevel, oldPos, newPos);
    }
}
