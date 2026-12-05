package net.bethetka.livebreech.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.sublevel.plot.heat.HeatMapPropagationState;
import dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import java.util.ArrayDeque;
import java.util.Collection;
import net.bethetka.livebreech.cannon.HeatMapMergeHelper;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelHeatMapManager.class, remap = false)
public abstract class SubLevelHeatMapManagerMixin implements HeatMapMergeHelper {

    @Shadow
    @Final
    private static BlockPos[] DIRECTION_OFFSETS;

    @Shadow
    @Final
    private Long2IntOpenHashMap subLevelSplits;

    @Shadow
    @Final
    private ObjectList<BlockPos> floodfill;

    @Shadow
    @Final
    private ObjectList<BlockPos> removed;

    @Shadow
    @Final
    private ObjectList<BlockPos> newStarts;

    @Shadow
    private HeatMapPropagationState state;

    @Shadow
    private boolean initialized;

    @Shadow
    private boolean isSolidAt(BlockPos blockPos) {
        throw new AssertionError();
    }

    @Shadow
    private boolean heatMapContains(BlockPos neighbor) {
        throw new AssertionError();
    }

    @Shadow
    private short heatMapGet(BlockPos blockPos) {
        throw new AssertionError();
    }

    @Shadow
    private void heatMapSet(BlockPos blockPos, short value) {
        throw new AssertionError();
    }

    /**
     * When a block is removed and immediately replaced at the same BlockPos in the same tick
     * (such as Create: Simulated MergingGlue breaking its glue block and moving the merged SubLevel's anchor onto it),
     * Sable's early return skipped re-enqueueing the block into floodfill/newStarts, leaving blocks placed earlier
     * in the same merge batch unheated (heat = 0) and prone to falsely splitting off.
     */
    @WrapOperation(
            method = "onSolidAdded",
            at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectList;remove(Ljava/lang/Object;)Z")
    )
    private boolean lb$preservePropagationOnReplacedBlock(ObjectList<BlockPos> instance, Object blockPosObj, Operation<Boolean> original) {
        boolean wasRemoved = original.call(instance, blockPosObj);
        if (wasRemoved && blockPosObj instanceof BlockPos blockPos) {
            if (this.heatMapContains(blockPos)) {
                this.subLevelSplits.remove(blockPos.asLong());
                if (this.state == HeatMapPropagationState.FILLING) {
                    this.floodfill.add(blockPos);
                } else {
                    this.newStarts.add(blockPos);
                }
                return true;
            }
            // No heat recorded yet at this pos: fall through so onSolidAdded computes heat from neighbors
            return false;
        }
        return wasRemoved;
    }

    @Override
    public void lb$onBlocksMergedIntoSubLevel(Collection<BlockPos> movedNewPositions) {
        if (!this.initialized || movedNewPositions.isEmpty()) {
            return;
        }

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos pos : movedNewPositions) {
            if (!this.isSolidAt(pos)) {
                continue;
            }
            this.removed.remove(pos);
            if (this.heatMapContains(pos)) {
                this.subLevelSplits.remove(pos.asLong());
                queue.add(pos);
            } else {
                int minNeighborHeat = Integer.MAX_VALUE;
                for (BlockPos dir : DIRECTION_OFFSETS) {
                    BlockPos neighbor = pos.offset(dir);
                    if (this.heatMapContains(neighbor)) {
                        short heat = this.heatMapGet(neighbor);
                        if (heat < minNeighborHeat) {
                            minNeighborHeat = heat;
                        }
                    }
                }
                if (minNeighborHeat < Integer.MAX_VALUE) {
                    short assigned = (short) Math.min(Short.MAX_VALUE - 1, minNeighborHeat + 1);
                    this.heatMapSet(pos, assigned);
                    this.subLevelSplits.remove(pos.asLong());
                    queue.add(pos);
                }
            }
        }

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            short nextHeat = (short) Math.min(Short.MAX_VALUE - 1, this.heatMapGet(cur) + 1);
            for (BlockPos dir : DIRECTION_OFFSETS) {
                BlockPos next = cur.offset(dir);
                if (this.isSolidAt(next) && !this.heatMapContains(next)) {
                    this.heatMapSet(next, nextHeat);
                    this.subLevelSplits.remove(next.asLong());
                    queue.add(next);
                }
            }
        }
    }
}
