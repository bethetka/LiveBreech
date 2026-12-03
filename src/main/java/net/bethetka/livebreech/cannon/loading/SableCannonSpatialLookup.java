package net.bethetka.livebreech.cannon.loading;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;

/**
 * Spatial bridge allowing World or Parent-SubLevel Cannon Loaders, Pistons, Ram Rods, and Worms
 * to interact seamlessly with Big Cannon blocks living inside a Child Sable SubLevel.
 */
public final class SableCannonSpatialLookup {

    private static final double MAX_CENTER_DIST_SQR = 0.45 * 0.45;
    private static final double MIN_AXIS_ALIGNMENT_DOT = 0.94; // ~19 deg tolerance

    private SableCannonSpatialLookup() {
    }

    public record CannonTarget(
            SubLevel subLevel,
            BlockPos plotPos,
            BlockState cannonState,
            IBigCannonBlockEntity cannonBE,
            Direction mappedDir,
            boolean aligned
    ) {
    }

    /**
     * Resolves a Big Cannon block inside another Sable SubLevel occupying the same physical world space
     * as {@code sourcePos} (which may itself be in the main World or on a Parent SubLevel).
     */
    @Nullable
    public static CannonTarget findCannonAt(Level level, BlockPos sourcePos, @Nullable Direction sourceDir) {
        SubLevel sourceSub = Sable.HELPER.getContaining(level, sourcePos);
        Vec3 worldCenter = sourceSub != null
                ? sourceSub.logicalPose().transformPosition(Vec3.atCenterOf(sourcePos))
                : Vec3.atCenterOf(sourcePos);

        Vec3 worldDir = null;
        if (sourceDir != null) {
            Vec3 localDir = new Vec3(sourceDir.getStepX(), sourceDir.getStepY(), sourceDir.getStepZ());
            worldDir = sourceSub != null
                    ? sourceSub.logicalPose().transformNormal(localDir).normalize()
                    : localDir;
        }

        BoundingBox3d queryBox = new BoundingBox3d(
                worldCenter.x - 0.45, worldCenter.y - 0.45, worldCenter.z - 0.45,
                worldCenter.x + 0.45, worldCenter.y + 0.45, worldCenter.z + 0.45
        );

        CannonTarget bestAligned = null;
        CannonTarget bestUnaligned = null;

        for (SubLevel candidate : Sable.HELPER.getAllIntersecting(level, queryBox)) {
            if (candidate == null || candidate.isRemoved() || candidate == sourceSub) {
                continue;
            }
            Vec3 plotCenter = candidate.logicalPose().transformPositionInverse(worldCenter);
            BlockPos plotPos = BlockPos.containing(plotCenter);
            if (plotCenter.distanceToSqr(Vec3.atCenterOf(plotPos)) > MAX_CENTER_DIST_SQR) {
                continue;
            }

            BlockState state = level.getBlockState(plotPos);
            if (state.isAir() || !(state.getBlock() instanceof BigCannonBlock cBlock)) {
                continue;
            }
            if (!(level.getBlockEntity(plotPos) instanceof IBigCannonBlockEntity cbe)) {
                continue;
            }

            Direction cannonFacing = cBlock.getFacing(state);
            Direction mappedDir = cannonFacing;
            boolean aligned = true;

            if (worldDir != null) {
                Vec3 cannonLocalDir = candidate.logicalPose().transformNormalInverse(worldDir).normalize();
                mappedDir = Direction.getNearest(cannonLocalDir.x, cannonLocalDir.y, cannonLocalDir.z);
                Vec3 barrelWorldAxis = candidate.logicalPose()
                        .transformNormal(new Vec3(cannonFacing.getStepX(), cannonFacing.getStepY(), cannonFacing.getStepZ()))
                        .normalize();
                aligned = Math.abs(barrelWorldAxis.dot(worldDir)) >= MIN_AXIS_ALIGNMENT_DOT
                        && mappedDir.getAxis() == cannonFacing.getAxis();
            }

            CannonTarget target = new CannonTarget(candidate, plotPos, state, cbe, mappedDir, aligned);
            if (aligned) {
                bestAligned = target;
                break;
            } else if (bestUnaligned == null) {
                bestUnaligned = target;
            }
        }

        return bestAligned != null ? bestAligned : bestUnaligned;
    }

    /**
     * Re-orients a munition / loader head / extension pole BlockState from {@code fromDir}
     * (in loader space) to {@code toDir} (in cannon SubLevel plot space, or vice versa).
     */
    public static BlockState alignState(BlockState state, @Nullable Direction fromDir, @Nullable Direction toDir) {
        if (state == null || state.isAir() || fromDir == null || toDir == null || fromDir == toDir) {
            return state;
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction oldFacing = state.getValue(BlockStateProperties.FACING);
            if (oldFacing == fromDir) {
                return state.setValue(BlockStateProperties.FACING, toDir);
            } else if (oldFacing == fromDir.getOpposite()) {
                return state.setValue(BlockStateProperties.FACING, toDir.getOpposite());
            } else if (oldFacing.getAxis() == fromDir.getAxis()) {
                return state.setValue(BlockStateProperties.FACING, toDir);
            }
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            if (state.getValue(BlockStateProperties.AXIS) == fromDir.getAxis()) {
                return state.setValue(BlockStateProperties.AXIS, toDir.getAxis());
            }
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && toDir.getAxis().isHorizontal()) {
            Direction oldFacing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (oldFacing == fromDir) {
                return state.setValue(BlockStateProperties.HORIZONTAL_FACING, toDir);
            } else if (oldFacing == fromDir.getOpposite()) {
                return state.setValue(BlockStateProperties.HORIZONTAL_FACING, toDir.getOpposite());
            }
        }
        return state;
    }

    public static StructureBlockInfo alignBlockInfo(StructureBlockInfo info, @Nullable Direction fromDir, @Nullable Direction toDir) {
        if (info == null || info.state().isAir() || fromDir == null || toDir == null || fromDir == toDir) {
            return info;
        }
        BlockState aligned = alignState(info.state(), fromDir, toDir);
        if (aligned == info.state()) {
            return info;
        }
        return new StructureBlockInfo(info.pos(), aligned, info.nbt());
    }
}
