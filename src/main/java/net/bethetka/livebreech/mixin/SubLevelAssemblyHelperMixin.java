package net.bethetka.livebreech.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class SubLevelAssemblyHelperMixin {

    @Inject(method = "moveBlocks", at = @At("HEAD"))
    private static void lb$beforeMoveBlocks(
            ServerLevel level,
            SubLevelAssemblyHelper.AssemblyTransform transform,
            Iterable<BlockPos> blocks,
            CallbackInfo ci,
            @Share("lbMoveCtx") LocalRef<SableCannonAssembly.MovedSubLevelContext> ctxRef
    ) {
        ctxRef.set(SableCannonAssembly.captureBeforeBlocksMoved(level, transform, blocks));
    }

    @Inject(method = "moveBlocks", at = @At("TAIL"))
    private static void lb$afterMoveBlocks(
            ServerLevel level,
            SubLevelAssemblyHelper.AssemblyTransform transform,
            Iterable<BlockPos> blocks,
            CallbackInfo ci,
            @Share("lbMoveCtx") LocalRef<SableCannonAssembly.MovedSubLevelContext> ctxRef
    ) {
        SableCannonAssembly.MovedSubLevelContext ctx = ctxRef.get();
        if (ctx != null) {
            SableCannonAssembly.handleAfterBlocksMoved(level, transform, ctx);
        }
    }
}
