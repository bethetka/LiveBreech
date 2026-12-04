package net.bethetka.livebreech.cannon;

import net.bethetka.livebreech.LiveBreech;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.MountedAutocannonContraption;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBarrelBlock;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock;
import rbasamoyai.createbigcannons.cannons.autocannon.IAutocannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AutocannonBreechBlock;
import rbasamoyai.createbigcannons.cannons.autocannon.material.AutocannonMaterial;
import rbasamoyai.createbigcannons.cannons.autocannon.recoil_spring.AutocannonRecoilSpringBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.BigCannonBreechStrengthHandler;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.cannons.big_cannons.material.BigCannonMaterial;
import rbasamoyai.createbigcannons.crafting.casting.CannonCastShape;

public class SableCannonAssembly {

    public record CollectedCannon(
            SableCannonKind kind,
            Direction initialOrientation,
            BlockPos startPosWorld,
            Set<BlockPos> blocks,
            float weightForStress,
            @Nullable ResourceLocation materialId,
            boolean hasWeldedPenalty,
            boolean dropMortar,
            int maxSafeCharges
    ) {
    }

    public static boolean isSupportedCannonBlock(Block block) {
        return block instanceof BigCannonBlock
                || block instanceof AutocannonBlock
                || SableMediumCannonBridge.isMediumCannonBlock(block);
    }

    public static boolean isCannonSubLevel(ServerLevel level, @Nullable SubLevel subLevel) {
        if (subLevel == null) {
            return false;
        }
        if (SableCannonRegistry.findBySubLevel(level, subLevel.getUniqueId()) != null) {
            return true;
        }
        if (subLevel instanceof ServerSubLevel serverSub) {
            CompoundTag userData = serverSub.getUserDataTag();
            return userData != null && userData.getBoolean(SableCannonAttachment.NBT_KEY) && !userData.getBoolean("Detached");
        }
        return false;
    }

    /**
     * Called by {@link dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener#afterMove} when Sable moves
     * a cannon mount block between World and a SubLevel (or between SubLevels) during assembly/disassembly/splitting.
     * Transfers cannon ownership seamlessly from {@code oldPos} to {@code newPos} without disassembling the cannon.
     */
    public static void onMountMovedBySubLevelAssembly(
            ServerLevel originLevel,
            ServerLevel resultingLevel,
            BlockPos oldPos,
            BlockPos newPos
    ) {
        if (!(originLevel.getBlockEntity(oldPos) instanceof SableCannonMount oldMount) || !oldMount.lb$hasSableCannon()) {
            return;
        }
        SableCannonAttachment oldAtt = oldMount.lb$getSableCannon();
        if (oldAtt == null) {
            return;
        }

        UUID subLevelId = oldAtt.getSubLevelId();
        UUID seatUuid = oldAtt.getSeatEntityUuid();

        // Silently detach the old mount BEFORE moveBlocks removes oldPos, so oldMount.remove() will NOT disassemble the cannon
        oldAtt.releaseConstraint();
        oldMount.lb$setSableCannon(null);
        oldMount.lb$setRunningState(false);

        if (resultingLevel.getBlockEntity(newPos) instanceof SableCannonMount newMount) {
            SableCannonAttachment newAtt = newMount.lb$getSableCannon();
            if (newAtt == null) {
                newAtt = oldAtt;
                newMount.lb$setSableCannon(newAtt);
            }
            newAtt.setSeatEntityUuid(seatUuid);
            newAtt.releaseConstraint();
            newMount.lb$setRunningState(true);

            SubLevel newParent = Sable.HELPER.getContaining(resultingLevel, newPos);
            UUID newParentId = (newParent instanceof ServerSubLevel s && !s.isRemoved() && !s.getUniqueId().equals(subLevelId))
                    ? s.getUniqueId() : null;
            newAtt.setParentSubLevelId(newParentId);
            newAtt.setActiveConstraintParentId(null);

            SableCannonRegistry.unregister(originLevel, subLevelId);
            SableCannonRegistry.register(resultingLevel, subLevelId, newMount);

            ServerSubLevel cannonSub = newAtt.resolveServerSubLevel(resultingLevel);
            if (cannonSub != null) {
                CompoundTag userData = cannonSub.getUserDataTag();
                if (userData == null) {
                    userData = new CompoundTag();
                }
                userData.putBoolean(SableCannonAttachment.NBT_KEY, true);
                userData.putBoolean("Detached", false);
                userData.putLong("MountPos", newPos.asLong());
                cannonSub.setUserDataTag(userData);
            }

            newMount.lb$syncToClients();
        } else {
            SableCannonRegistry.unregister(originLevel, subLevelId);
        }
    }

    private static Set<BlockPos> collectProtectedCannonBlocks(ServerLevel level, SubLevel cannonSubLevel) {
        Set<BlockPos> protectedBlocks = new HashSet<>();
        SableCannonMount parentMount = SableCannonRegistry.findBySubLevel(level, cannonSubLevel.getUniqueId());
        if (parentMount == null || parentMount.lb$getSableCannon() == null) {
            protectedBlocks.add(cannonSubLevel.getPlot().getCenterBlock().immutable());
            return protectedBlocks;
        }
        SableCannonAttachment parentAtt = parentMount.lb$getSableCannon();
        protectedBlocks.add(parentAtt.getPlotAnchor().immutable());
        protectedBlocks.add(parentAtt.getPlotStartPos().immutable());
        protectedBlocks.add(parentAtt.getPlotBreechPos().immutable());

        Direction dir = parentAtt.getInitialOrientation();
        SableCannonKind kind = parentAtt.getKind();
        BlockPos[] seeds = {parentAtt.getPlotAnchor(), parentAtt.getPlotBreechPos(), parentAtt.getPlotStartPos()};
        for (BlockPos seed : seeds) {
            for (Direction step : new Direction[]{dir, dir.getOpposite()}) {
                BlockPos cursor = seed;
                for (int i = 0; i < AbstractMountedCannonContraption.getMaxCannonLength() + 2; i++) {
                    cursor = cursor.relative(step);
                    Block b = level.getBlockState(cursor).getBlock();
                    boolean matchesKind = switch (kind) {
                        case BIG_CANNON -> b instanceof BigCannonBlock;
                        case AUTOCANNON -> b instanceof AutocannonBlock;
                        case MEDIUM_CANNON -> SableMediumCannonBridge.isMediumCannonBlock(b);
                    };
                    if (!matchesKind) {
                        break;
                    }
                    protectedBlocks.add(cursor.immutable());
                }
            }
        }
        return protectedBlocks;
    }

    /**
     * Attempts to assemble the cannon at mount.lb$getAssemblyPos() into a Sable ServerSubLevel.
     *
     * @return true if this mount was handled by LiveBreech (either assembled or intentionally skipped due to axis mismatch),
     *         false if the block is NOT one of our supported cannon types (allowing vanilla CBC fallback).
     */
    public static boolean tryAssemble(ServerLevel level, SableCannonMount mount) throws AssemblyException {
        if (mount.lb$hasSableCannon()) {
            return true;
        }

        BlockPos mountPos = mount.lb$asBlockEntity().getBlockPos();
        BlockPos assemblyPos = mount.lb$getAssemblyPos();
        if (level.isOutsideBuildHeight(assemblyPos)) {
            throw CannonMountBlockEntity.cannonBlockOutsideOfWorld(assemblyPos);
        }

        SubLevel targetContainingSub = Sable.HELPER.getContaining(level, assemblyPos);

        BlockState startState = level.getBlockState(assemblyPos);
        Block startBlock = startState.getBlock();
        if (!isSupportedCannonBlock(startBlock)) {
            return false;
        }

        CollectedCannon collected;
        if (startBlock instanceof BigCannonBlock) {
            collected = collectBigCannonBlocks(level, assemblyPos);
        } else if (startBlock instanceof AutocannonBlock) {
            collected = collectAutocannonBlocks(level, assemblyPos);
        } else {
            collected = SableMediumCannonBridge.collectMediumCannonBlocks(level, assemblyPos);
        }

        if (collected == null || collected.blocks().isEmpty()) {
            return true;
        }

        // Prevent re-assembling blocks that belong to an already-assembled parent cannon SubLevel
        // while allowing a separate secondary cannon mounted ON a cannon SubLevel to assemble normally!
        if (targetContainingSub != null && isCannonSubLevel(level, targetContainingSub)) {
            Set<BlockPos> protectedBlocks = collectProtectedCannonBlocks(level, targetContainingSub);
            for (BlockPos p : collected.blocks()) {
                if (protectedBlocks.contains(p)) {
                    throw new AssemblyException(Component.literal("Cannot re-assemble blocks of an already assembled cannon"));
                }
            }
        }

        Direction facing1 = collected.initialOrientation();
        if (mount.lb$requiresHorizontalAxisMatch()) {
            Direction mountFacing = mount.lb$getMountHorizontalFacing();
            if (mountFacing != null && mountFacing.getAxis() != facing1.getAxis() && facing1.getAxis().isHorizontal()) {
                return true;
            }
        }

        BoundingBox3i bounds = computeBounds(collected.blocks());
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, assemblyPos, collected.blocks(), bounds);
        if (subLevel == null || subLevel.isRemoved()) {
            LiveBreech.LOGGER.error("Failed to create Sable SubLevel for cannon at {}", assemblyPos);
            return true;
        }

        BlockPos plotAnchor = subLevel.getPlot().getCenterBlock();
        BlockPos startOffset = collected.startPosWorld().subtract(assemblyPos);
        BlockPos plotStartPos = plotAnchor.offset(startOffset);

        // Tag SubLevel userData so it is identifiable even on disk
        CompoundTag userData = subLevel.getUserDataTag();
        if (userData == null) {
            userData = new CompoundTag();
        }
        userData.putBoolean(SableCannonAttachment.NBT_KEY, true);
        userData.putBoolean("Detached", false);
        userData.putString("CannonKind", collected.kind().getSerializedName());
        userData.putLong("MountPos", mountPos.asLong());
        subLevel.setUserDataTag(userData);

        SableCannonAttachment attachment = new SableCannonAttachment(
                subLevel.getUniqueId(),
                collected.kind(),
                facing1,
                plotAnchor,
                plotStartPos,
                collected.blocks().size(),
                collected.weightForStress(),
                collected.materialId(),
                collected.hasWeldedPenalty(),
                collected.dropMortar()
        );
        attachment.setDisplayMaxSafeCharges(collected.maxSafeCharges());
        if (targetContainingSub instanceof ServerSubLevel parentServerSub && !parentServerSub.isRemoved()) {
            attachment.setParentSubLevelId(parentServerSub.getUniqueId());
        }
        if (collected.kind() == SableCannonKind.AUTOCANNON) {
            BlockState plotBreechState = level.getBlockState(plotStartPos);
            boolean isHandle = plotBreechState.hasProperty(AutocannonBreechBlock.HANDLE)
                    && plotBreechState.getValue(AutocannonBreechBlock.HANDLE);
            attachment.setHandleAutocannon(isHandle);
        }

        mount.lb$setSableCannon(attachment);
        mount.lb$setRunningState(true);
        mount.lb$setTargetPitch(0.0f);
        mount.lb$setTargetYaw(facing1.toYRot());

        SableCannonRegistry.register(level, subLevel.getUniqueId(), mount);

        SubLevelPhysicsSystem physicsSystem = SubLevelPhysicsSystem.get(level);
        if (physicsSystem != null) {
            // If we assembled on top of another active cannon SubLevel, re-pin the parent first after its CoM shifted
            if (targetContainingSub instanceof ServerSubLevel parentSub && !parentSub.isRemoved()) {
                SableCannonMount parentCannonMount = SableCannonRegistry.findBySubLevel(level, parentSub.getUniqueId());
                if (parentCannonMount != null && parentCannonMount.lb$getSableCannon() != null) {
                    SableCannonPhysicsController.pinPose(level, physicsSystem, parentCannonMount, parentCannonMount.lb$getSableCannon(), parentSub, true);
                }
            }
            SableCannonPhysicsController.ensureConstraint(level, physicsSystem, mount, attachment, subLevel);
            SableCannonPhysicsController.pinPose(level, physicsSystem, mount, attachment, subLevel, true);
            subLevel.updateLastPose();
        }

        mount.lb$syncToClients();
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(level, mountPos);
        return true;
    }

    public static void disassemble(ServerLevel level, SableCannonMount mount) {
        SableCannonAttachment att = mount.lb$getSableCannon();
        if (att == null) {
            return;
        }

        att.discardSeat(level);
        att.releaseConstraint();
        SableCannonRegistry.unregister(level, att.getSubLevelId());

        ServerSubLevel subLevel = att.resolveServerSubLevel(level);
        BlockPos assemblyPos = mount.lb$getAssemblyPos();

        if (subLevel != null && !subLevel.isRemoved()) {
            // Drop cached mortar round if any
            if (!att.getCachedMortarRound().isEmpty()) {
                Vec3 worldDrop = att.plotToWorld(subLevel, Vec3.atCenterOf(att.getPlotStartPos()));
                level.addFreshEntity(new ItemEntity(level, worldDrop.x, worldDrop.y, worldDrop.z, att.getCachedMortarRound().copy()));
                att.setCachedMortarRound(ItemStack.EMPTY);
            }

            // Gather all remaining non-air blocks in the SubLevel's plot
            List<BlockPos> plotBlocks = new ArrayList<>();
            BoundingBox3ic plotBounds = subLevel.getPlot().getBoundingBox();
            if (plotBounds != null && plotBounds.volume() > 0) {
                for (int x = plotBounds.minX(); x <= plotBounds.maxX(); x++) {
                    for (int y = plotBounds.minY(); y <= plotBounds.maxY(); y++) {
                        for (int z = plotBounds.minZ(); z <= plotBounds.maxZ(); z++) {
                            BlockPos p = new BlockPos(x, y, z);
                            if (!level.getBlockState(p).isAir()) {
                                plotBlocks.add(p);
                            }
                        }
                    }
                }
            }

            // Normalize any assembled-only animation state on autocannons/mediumcannons
            cleanupDisassemblyBlocks(level, plotBlocks);

            // Partition into blocks whose destination in world/parent-plot is free vs obstructed
            BlockPos plotAnchor = att.getPlotAnchor();
            BlockPos mountPos = mount.lb$asBlockEntity().getBlockPos();
            List<BlockPos> movable = new ArrayList<>();
            List<BlockPos> obstructed = new ArrayList<>();

            for (BlockPos plotPos : plotBlocks) {
                BlockPos destPos = assemblyPos.offset(plotPos.subtract(plotAnchor));
                if (destPos.equals(mountPos) || level.isOutsideBuildHeight(destPos)) {
                    obstructed.add(plotPos);
                    continue;
                }
                BlockState destState = level.getBlockState(destPos);
                if (destState.isAir() || destState.canBeReplaced()) {
                    movable.add(plotPos);
                } else {
                    obstructed.add(plotPos);
                }
            }

            if (!movable.isEmpty()) {
                SubLevelAssemblyHelper.AssemblyTransform transform = new SubLevelAssemblyHelper.AssemblyTransform(
                        plotAnchor,
                        assemblyPos,
                        0,
                        Rotation.NONE,
                        level
                );
                SubLevelAssemblyHelper.moveBlocks(level, transform, movable);
            }

            // Drop any blocks that couldn't fit back into world (e.g. player-built obstructions)
            for (BlockPos plotPos : obstructed) {
                BlockState state = level.getBlockState(plotPos);
                BlockEntity be = level.getBlockEntity(plotPos);
                Vec3 worldDrop = att.plotToWorld(subLevel, Vec3.atCenterOf(plotPos));
                List<ItemStack> drops = Block.getDrops(state, level, plotPos, be);
                for (ItemStack drop : drops) {
                    Containers.dropItemStack(level, worldDrop.x, worldDrop.y, worldDrop.z, drop);
                }
                level.removeBlock(plotPos, false);
            }

            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null && !subLevel.isRemoved()) {
                subLevel.deleteAllEntities();
                container.removeSubLevel(subLevel, SubLevelRemovalReason.REMOVED);
            }

            AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(level, mountPos);
        }

        mount.lb$setSableCannon(null);
        mount.lb$setRunningState(false);
        mount.lb$setTargetPitch(0.0f);
        mount.lb$syncToClients();
    }

    private static void cleanupDisassemblyBlocks(ServerLevel level, List<BlockPos> plotBlocks) {
        for (BlockPos pos : plotBlocks) {
            BlockState state = level.getBlockState(pos);
            if (state.hasProperty(AutocannonBarrelBlock.ASSEMBLED) && state.getValue(AutocannonBarrelBlock.ASSEMBLED)) {
                level.setBlock(pos, state.setValue(AutocannonBarrelBlock.ASSEMBLED, false), 2);
            } else {
                BlockState normalized = SableMediumCannonBridge.normalizeDisassembledState(state);
                if (normalized != state) {
                    level.setBlock(pos, normalized, 2);
                }
            }
            if (level.getBlockEntity(pos) instanceof AutocannonRecoilSpringBlockEntity springBE) {
                springBE.toAnimate.clear();
            }
        }
        SableMediumCannonBridge.cleanupMediumCannonDisassembly(level, plotBlocks);
    }

    private static BoundingBox3i computeBounds(Set<BlockPos> blocks) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : blocks) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        return new BoundingBox3i(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Nullable
    private static CollectedCannon collectBigCannonBlocks(ServerLevel level, BlockPos pos) throws AssemblyException {
        BlockState startState = level.getBlockState(pos);
        if (!(startState.getBlock() instanceof BigCannonBlock startCannon)) {
            return null;
        }
        if (!startCannon.isComplete(startState)) {
            throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(pos);
        }
        if (hasCannonLoaderInside(level, pos)) {
            throw AbstractMountedCannonContraption.cannonLoaderInsideDuringAssembly(pos);
        }

        BigCannonMaterial material = startCannon.getCannonMaterial();
        BigCannonEnd startEnd = startCannon.getOpeningType(level, startState, pos);

        Set<BlockPos> cannonBlocks = new LinkedHashSet<>();
        cannonBlocks.add(pos.immutable());

        int cannonLength = 1;
        Direction cannonFacing = startCannon.getFacing(startState);
        Direction positive = Direction.get(Direction.AxisDirection.POSITIVE, cannonFacing.getAxis());
        Direction negative = positive.getOpposite();

        BlockPos cursor = pos;
        BlockState nextState = level.getBlockState(pos.relative(positive));
        BigCannonEnd positiveEnd = startEnd;
        while (nextState.getBlock() instanceof BigCannonBlock nextCannon
                && isBigCannonConnected(level, nextState, cursor.relative(positive), positive, material)) {
            cursor = cursor.relative(positive);
            if (!nextCannon.isComplete(nextState)) {
                throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(cursor);
            }
            cannonBlocks.add(cursor.immutable());
            cannonLength++;
            positiveEnd = nextCannon.getOpeningType(level, nextState, cursor);
            if (hasCannonLoaderInside(level, cursor)) {
                throw AbstractMountedCannonContraption.cannonLoaderInsideDuringAssembly(cursor);
            }
            nextState = level.getBlockState(cursor.relative(positive));
            if (cannonLength > AbstractMountedCannonContraption.getMaxCannonLength()) {
                throw AbstractMountedCannonContraption.cannonTooLarge();
            }
            if (positiveEnd != BigCannonEnd.OPEN) {
                break;
            }
        }
        BlockPos positiveEndPos = positiveEnd == BigCannonEnd.OPEN ? cursor : cursor.relative(negative);

        cursor = pos;
        nextState = level.getBlockState(pos.relative(negative));
        BigCannonEnd negativeEnd = startEnd;
        while (nextState.getBlock() instanceof BigCannonBlock nextCannon
                && isBigCannonConnected(level, nextState, cursor.relative(negative), negative, material)) {
            cursor = cursor.relative(negative);
            if (!nextCannon.isComplete(nextState)) {
                throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(cursor);
            }
            cannonBlocks.add(cursor.immutable());
            cannonLength++;
            negativeEnd = nextCannon.getOpeningType(level, nextState, cursor);
            if (hasCannonLoaderInside(level, cursor)) {
                throw AbstractMountedCannonContraption.cannonLoaderInsideDuringAssembly(cursor);
            }
            nextState = level.getBlockState(cursor.relative(negative));
            if (cannonLength > AbstractMountedCannonContraption.getMaxCannonLength()) {
                throw AbstractMountedCannonContraption.cannonTooLarge();
            }
            if (negativeEnd != BigCannonEnd.OPEN) {
                break;
            }
        }
        BlockPos negativeEndPos = negativeEnd == BigCannonEnd.OPEN ? cursor : cursor.relative(positive);

        if (positiveEnd == negativeEnd) {
            throw AbstractMountedCannonContraption.invalidCannon();
        }

        boolean openEndFlag = positiveEnd == BigCannonEnd.OPEN;
        Direction initialOrientation = openEndFlag ? positive : negative;
        BlockPos startPosWorld = openEndFlag ? negativeEndPos : positiveEndPos;

        boolean hasWeldedPenalty = false;
        for (BlockPos bp : cannonBlocks) {
            if (level.getBlockEntity(bp) instanceof IBigCannonBlockEntity cbe && cbe.cannonBehavior().isWelded()) {
                hasWeldedPenalty = true;
                break;
            }
        }

        BlockPos breechWorldPos = startPosWorld.relative(initialOrientation.getOpposite());
        BlockState breechState = level.getBlockState(breechWorldPos);
        boolean dropMortar = breechState.getBlock() instanceof BigCannonBlock cblock
                && cblock.getCannonShape() == CannonCastShape.DROP_MORTAR_END;

        int materialStrength = material.properties().maxSafePropellantStress();
        int maxSafeCharges = Math.min(materialStrength, BigCannonBreechStrengthHandler.getStrength(breechState.getBlock(), materialStrength));
        if (hasWeldedPenalty) {
            maxSafeCharges -= material.properties().weldStressPenalty();
        }
        maxSafeCharges = Math.max(maxSafeCharges, 0);

        float weight = cannonBlocks.size() * material.properties().weight();
        return new CollectedCannon(
                SableCannonKind.BIG_CANNON,
                initialOrientation,
                startPosWorld,
                cannonBlocks,
                weight,
                material.name(),
                hasWeldedPenalty,
                dropMortar,
                maxSafeCharges
        );
    }

    private static boolean hasCannonLoaderInside(LevelAccessor level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof IBigCannonBlockEntity cannon)) {
            return false;
        }
        BlockState containedState = cannon.cannonBehavior().block().state();
        return IBigCannonBlockEntity.isValidLoader(null, new StructureBlockInfo(BlockPos.ZERO, containedState, null));
    }

    private static boolean isBigCannonConnected(LevelAccessor level, BlockState state, BlockPos pos, Direction connection, BigCannonMaterial material) {
        BigCannonBlock cBlock = (BigCannonBlock) state.getBlock();
        if (cBlock.getCannonMaterialInLevel(level, state, pos) != material) {
            return false;
        }
        return level.getBlockEntity(pos) instanceof IBigCannonBlockEntity cbe
                && level.getBlockEntity(pos.relative(connection.getOpposite())) instanceof IBigCannonBlockEntity cbe1
                && cbe.cannonBehavior().isConnectedTo(connection.getOpposite())
                && cbe1.cannonBehavior().isConnectedTo(connection);
    }

    @Nullable
    private static CollectedCannon collectAutocannonBlocks(ServerLevel level, BlockPos pos) throws AssemblyException {
        BlockState startState = level.getBlockState(pos);
        if (!(startState.getBlock() instanceof AutocannonBlock startCannon)) {
            return null;
        }
        if (!startCannon.isComplete(startState)) {
            throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(pos);
        }

        AutocannonMaterial material = startCannon.getAutocannonMaterial();
        boolean isStartBreech = startCannon.isBreechMechanism(startState);

        Set<BlockPos> cannonBlocks = new LinkedHashSet<>();
        cannonBlocks.add(pos.immutable());

        int cannonLength = 1;
        Direction cannonFacing = startCannon.getFacing(startState);
        Direction positive = Direction.get(Direction.AxisDirection.POSITIVE, cannonFacing.getAxis());
        Direction negative = positive.getOpposite();

        BlockPos cursor = pos;
        BlockState nextState = level.getBlockState(pos.relative(positive));
        boolean positiveBreech = false;
        while (nextState.getBlock() instanceof AutocannonBlock cBlock
                && isAutocannonConnected(level, nextState, cursor.relative(positive), positive, material)) {
            cursor = cursor.relative(positive);
            if (!cBlock.isComplete(nextState)) {
                throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(cursor);
            }
            cannonBlocks.add(cursor.immutable());
            cannonLength++;
            positiveBreech = cBlock.isBreechMechanism(nextState);
            if (positiveBreech && isStartBreech) {
                throw AbstractMountedCannonContraption.invalidCannon();
            }
            if (positiveBreech && cBlock.getFacing(nextState) != negative) {
                throw AbstractMountedCannonContraption.incorrectBreechDirection(cursor);
            }
            nextState = level.getBlockState(cursor.relative(positive));
            if (cannonLength > AbstractMountedCannonContraption.getMaxCannonLength()) {
                throw AbstractMountedCannonContraption.cannonTooLarge();
            }
            if (positiveBreech) {
                break;
            }
        }
        BlockPos positiveEndPos = positiveBreech ? cursor : cursor.relative(negative);

        cursor = pos;
        nextState = level.getBlockState(pos.relative(negative));
        boolean negativeBreech = false;
        while (nextState.getBlock() instanceof AutocannonBlock cBlock
                && isAutocannonConnected(level, nextState, cursor.relative(negative), negative, material)) {
            cursor = cursor.relative(negative);
            if (!cBlock.isComplete(nextState)) {
                throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(cursor);
            }
            cannonBlocks.add(cursor.immutable());
            cannonLength++;
            negativeBreech = cBlock.isBreechMechanism(nextState);
            if (negativeBreech && isStartBreech) {
                throw AbstractMountedCannonContraption.invalidCannon();
            }
            if (negativeBreech && cBlock.getFacing(nextState) != positive) {
                throw AbstractMountedCannonContraption.incorrectBreechDirection(cursor);
            }
            nextState = level.getBlockState(cursor.relative(negative));
            if (cannonLength > AbstractMountedCannonContraption.getMaxCannonLength()) {
                throw AbstractMountedCannonContraption.cannonTooLarge();
            }
            if (negativeBreech) {
                break;
            }
        }
        BlockPos negativeEndPos = negativeBreech ? cursor : cursor.relative(positive);

        if (cannonLength < 2 || (positiveBreech && negativeBreech)) {
            throw AbstractMountedCannonContraption.invalidCannon();
        }

        BlockPos startPosWorld = !positiveBreech && !negativeBreech ? pos : negativeBreech ? negativeEndPos : positiveEndPos;
        BlockState breechState = level.getBlockState(startPosWorld);
        if (!(breechState.getBlock() instanceof AutocannonBreechBlock)) {
            throw MountedAutocannonContraption.noAutocannonBreech();
        }
        Direction initialOrientation = breechState.getValue(BlockStateProperties.FACING);

        float weight = cannonBlocks.size() * material.properties().weight();
        return new CollectedCannon(
                SableCannonKind.AUTOCANNON,
                initialOrientation,
                startPosWorld,
                cannonBlocks,
                weight,
                material.name(),
                false,
                false,
                0
        );
    }

    private static boolean isAutocannonConnected(LevelAccessor level, BlockState state, BlockPos pos, Direction connection, AutocannonMaterial material) {
        AutocannonBlock cBlock = (AutocannonBlock) state.getBlock();
        if (cBlock.getAutocannonMaterialInLevel(level, state, pos) != material) {
            return false;
        }
        return level.getBlockEntity(pos) instanceof IAutocannonBlockEntity cbe
                && level.getBlockEntity(pos.relative(connection.getOpposite())) instanceof IAutocannonBlockEntity cbe1
                && cbe.cannonBehavior().isConnectedTo(connection.getOpposite())
                && cbe1.cannonBehavior().isConnectedTo(connection);
    }
}
