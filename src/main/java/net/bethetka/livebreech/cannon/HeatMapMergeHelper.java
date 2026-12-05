package net.bethetka.livebreech.cannon;

import java.util.Collection;
import net.minecraft.core.BlockPos;

/**
 * Duck interface mixed into Sable's {@code SubLevelHeatMapManager} to cleanly connect newly merged blocks
 * after {@code SubLevelAssemblyHelper.moveBlocks} so merged SubLevels never falsely split apart.
 */
public interface HeatMapMergeHelper {

    void lb$onBlocksMergedIntoSubLevel(Collection<BlockPos> movedNewPositions);
}
