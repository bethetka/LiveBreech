package com.cannontosable.cannon;

import com.cannontosable.CannonToSable;
import com.cannontosable.compat.SableMediumCannonCompat;
import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import rbasamoyai.createbigcannons.cannon_control.cannon_types.CBCCannonContraptionTypes;
import rbasamoyai.createbigcannons.cannon_control.cannon_types.ICannonContraptionType;

/**
 * Safe bridge to optional CBC Neo Warfare (Medium Cannon) compatibility.
 * Never directly references riftyboi.cbcmodernwarfare classes unless the mod is loaded.
 */
public final class SableMediumCannonBridge {

    private SableMediumCannonBridge() {
    }

    public static boolean isMediumCannonBlock(Block block) {
        return CannonToSable.isCbcNeoWarfareLoaded() && SableMediumCannonCompat.isMediumCannonBlock(block);
    }

    public static ICannonContraptionType getMediumCannonTypeOrFallback() {
        if (CannonToSable.isCbcNeoWarfareLoaded()) {
            return SableMediumCannonCompat.getMediumCannonType();
        }
        return CBCCannonContraptionTypes.BIG_CANNON;
    }

    @Nullable
    public static SableCannonAssembly.CollectedCannon collectMediumCannonBlocks(ServerLevel level, BlockPos assemblyPos) throws AssemblyException {
        if (!CannonToSable.isCbcNeoWarfareLoaded()) {
            return null;
        }
        return SableMediumCannonCompat.collectMediumCannonBlocks(level, assemblyPos);
    }

    public static void cleanupMediumCannonDisassembly(ServerLevel level, List<BlockPos> plotBlocks) {
        if (CannonToSable.isCbcNeoWarfareLoaded()) {
            SableMediumCannonCompat.cleanupDisassemblyBlocks(level, plotBlocks);
        }
    }

    public static void onMediumCannonRedstoneUpdate(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            boolean togglePower,
            int firePower
    ) {
        if (CannonToSable.isCbcNeoWarfareLoaded()) {
            SableMediumCannonCompat.onRedstoneUpdate(level, mount, att, subLevel, togglePower, firePower);
        }
    }

    public static void tickMediumCannon(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        if (CannonToSable.isCbcNeoWarfareLoaded()) {
            SableMediumCannonCompat.tick(level, mount, att, subLevel);
        }
    }

    public static ItemStack armInsertMediumCannon(Level level, SableCannonAttachment att, ItemStack stack, boolean simulate) {
        if (!CannonToSable.isCbcNeoWarfareLoaded()) {
            return stack;
        }
        return SableMediumCannonCompat.armInsert(level, att, stack, simulate);
    }

    @Nullable
    public static IItemHandler getMediumCannonItemHandler(Level level, SableCannonAttachment att) {
        if (!CannonToSable.isCbcNeoWarfareLoaded()) {
            return null;
        }
        return SableMediumCannonCompat.getItemHandler(level, att);
    }

    public static BlockState normalizeDisassembledState(BlockState state) {
        if (CannonToSable.isCbcNeoWarfareLoaded()) {
            return SableMediumCannonCompat.normalizeDisassembledState(state);
        }
        return state;
    }
}
