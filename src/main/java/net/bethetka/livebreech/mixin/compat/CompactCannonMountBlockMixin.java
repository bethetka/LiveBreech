package net.bethetka.livebreech.mixin.compat;

import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import riftyboi.cbcmodernwarfare.cannon_control.compact_mount.CompactCannonMountBlock;

@Mixin(CompactCannonMountBlock.class)
public abstract class CompactCannonMountBlockMixin implements BlockSubLevelAssemblyListener {

    @Override
    public void afterMove(ServerLevel originLevel, ServerLevel resultingLevel, BlockState newState, BlockPos oldPos, BlockPos newPos) {
        SableCannonAssembly.onMountMovedBySubLevelAssembly(originLevel, resultingLevel, oldPos, newPos);
    }
}
