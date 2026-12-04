package net.bethetka.livebreech.cannon;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.bethetka.livebreech.LiveBreech;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;

public class SableCannonPhysicsController {

    public static void ensureConstraint(
            ServerLevel level,
            SubLevelPhysicsSystem physicsSystem,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel cannonSubLevel
    ) {
        if (cannonSubLevel.isRemoved()) {
            return;
        }
        BlockPos assemblyPos = mount.lb$getAssemblyPos();
        SubLevel rawParent = Sable.HELPER.getContaining(level, assemblyPos);
        ServerSubLevel parent = (rawParent instanceof ServerSubLevel s && !s.isRemoved() && !s.getUniqueId().equals(cannonSubLevel.getUniqueId()))
                ? s : null;
        UUID parentId = parent != null ? parent.getUniqueId() : null;

        GenericConstraintHandle existing = att.getConstraint();
        if (existing != null && existing.isValid() && Objects.equals(att.getActiveConstraintParentId(), parentId)) {
            return;
        }

        att.releaseConstraint();

        Vector3d pos1 = new Vector3d(
                assemblyPos.getX() + 0.5,
                assemblyPos.getY() + 0.5,
                assemblyPos.getZ() + 0.5
        );
        BlockPos plotAnchor = att.getPlotAnchor();
        Vector3d pos2 = new Vector3d(
                plotAnchor.getX() + 0.5,
                plotAnchor.getY() + 0.5,
                plotAnchor.getZ() + 0.5
        );
        Quaterniond localQuat = att.computeLocalOrientation(mount.lb$getTargetYaw(), mount.lb$getTargetPitch());

        try {
            GenericConstraintConfiguration config = new GenericConstraintConfiguration(
                    pos1,
                    pos2,
                    localQuat,
                    new Quaterniond(),
                    EnumSet.allOf(ConstraintJointAxis.class)
            );
            GenericConstraintHandle handle = physicsSystem.getPipeline().addConstraint(parent, cannonSubLevel, config);
            if (handle != null) {
                handle.setContactsEnabled(false);
                att.setConstraint(handle);
                att.setActiveConstraintParentId(parentId);
                att.setParentSubLevelId(parentId);
            }
        } catch (Exception e) {
            LiveBreech.LOGGER.warn("Failed to create Sable constraint for cannon at {}: {}", assemblyPos, e.getMessage());
        }
    }

    public static void pinPose(
            ServerLevel level,
            SubLevelPhysicsSystem physicsSystem,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel cannonSubLevel,
            boolean updateConstraintFrame
    ) {
        if (cannonSubLevel.isRemoved()) {
            return;
        }

        BlockPos assemblyPos = mount.lb$getAssemblyPos();
        SableCannonAttachment.TargetPose target = att.computeTargetWorldPose(
                level,
                assemblyPos,
                mount.lb$getTargetYaw(),
                mount.lb$getTargetPitch(),
                cannonSubLevel
        );

        if (updateConstraintFrame) {
            GenericConstraintHandle constraint = att.getConstraint();
            if (constraint != null && constraint.isValid()) {
                Vector3d pos1 = new Vector3d(
                        assemblyPos.getX() + 0.5,
                        assemblyPos.getY() + 0.5,
                        assemblyPos.getZ() + 0.5
                );
                constraint.setFrame1(pos1, target.localOrientation());
            }
        }

        PhysicsPipeline pipeline = physicsSystem.getPipeline();
        pipeline.teleport(cannonSubLevel, target.comPos(), target.worldOrientation());
        cannonSubLevel.logicalPose().position().set(target.comPos());
        cannonSubLevel.logicalPose().orientation().set(target.worldOrientation());

        pipeline.resetVelocity(cannonSubLevel);
        ServerSubLevel parent = target.parentSubLevel();
        if (parent != null && !parent.isRemoved()) {
            RigidBodyHandle parentHandle = physicsSystem.getPhysicsHandle(parent);
            if (parentHandle != null && parentHandle.isValid()) {
                Vector3d parentLin = parentHandle.getLinearVelocity(new Vector3d());
                Vector3d parentAng = parentHandle.getAngularVelocity(new Vector3d());
                Pose3dc parentPose = parent.logicalPose();
                Vector3d rel = new Vector3d(target.comPos()).sub(parentPose.position());
                Vector3d lin = new Vector3d(parentAng).cross(rel).add(parentLin);
                pipeline.addLinearAndAngularVelocity(cannonSubLevel, lin, parentAng);
                cannonSubLevel.latestLinearVelocity.set(lin);
                cannonSubLevel.latestAngularVelocity.set(parentAng);
            }
        } else {
            cannonSubLevel.latestLinearVelocity.zero();
            cannonSubLevel.latestAngularVelocity.zero();
        }
        cannonSubLevel.updateBoundingBox();
    }

    public static boolean isAnchorIntact(ServerLevel level, SableCannonAttachment att) {
        BlockPos anchor = att.getPlotAnchor();
        if (!level.isLoaded(anchor)) {
            return true;
        }
        BlockState state = level.getBlockState(anchor);
        if (state.isAir()) {
            return false;
        }
        Block block = state.getBlock();
        return switch (att.getKind()) {
            case BIG_CANNON -> block instanceof BigCannonBlock;
            case AUTOCANNON -> block instanceof AutocannonBlock;
            case MEDIUM_CANNON -> SableMediumCannonBridge.isMediumCannonBlock(block);
        };
    }

    /**
     * Re-links cannon SubLevels loaded from disk to their mounts immediately before Rapier physics steps,
     * even if the mount BlockEntity has not ticked yet after world reload.
     */
    private static void relinkLoadedCannons(ServerLevel level, SubLevelPhysicsSystem physicsSystem) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (!(container instanceof ServerSubLevelContainer serverContainer)) {
            return;
        }
        for (ServerSubLevel sub : serverContainer.getAllSubLevels()) {
            if (sub.isRemoved() || SableCannonRegistry.findBySubLevel(level, sub.getUniqueId()) != null) {
                continue;
            }
            CompoundTag userData = sub.getUserDataTag();
            if (userData == null || !userData.getBoolean(SableCannonAttachment.NBT_KEY)
                    || userData.getBoolean("Detached") || !userData.contains("MountPos")) {
                continue;
            }
            BlockPos mountPos = BlockPos.of(userData.getLong("MountPos"));
            if (!level.isLoaded(mountPos)) {
                // Mount chunk is still loading: freeze velocity so the cannon doesn't fall before re-linking
                physicsSystem.getPipeline().resetVelocity(sub);
                sub.latestLinearVelocity.zero();
                sub.latestAngularVelocity.zero();
                continue;
            }
            if (level.getBlockEntity(mountPos) instanceof SableCannonMount mount) {
                SableCannonAttachment att = mount.lb$getSableCannon();
                if (att != null && sub.getUniqueId().equals(att.getSubLevelId())) {
                    SableCannonRegistry.register(level, sub.getUniqueId(), mount);
                    continue;
                }
            }
            // Mount is loaded but no longer holds this cannon (e.g. broken or detached)
            userData.putBoolean("Detached", true);
            sub.setUserDataTag(userData);
        }
    }

    private static int computeNestingDepth(ServerLevel level, SableCannonMount mount) {
        int depth = 0;
        SableCannonMount current = mount;
        while (depth < 16) {
            BlockPos pos = current.lb$asBlockEntity().getBlockPos();
            SubLevel containing = Sable.HELPER.getContaining(level, pos);
            if (containing == null) {
                break;
            }
            SableCannonMount parentMount = SableCannonRegistry.findBySubLevel(level, containing.getUniqueId());
            if (parentMount == null || parentMount == current) {
                break;
            }
            depth++;
            current = parentMount;
        }
        return depth;
    }

    private static Collection<SableCannonMount> getSortedActiveMounts(ServerLevel level) {
        Collection<SableCannonMount> mounts = SableCannonRegistry.getActiveMounts(level);
        if (mounts.size() <= 1) {
            return mounts;
        }
        List<SableCannonMount> sorted = new ArrayList<>(mounts);
        sorted.sort(Comparator.comparingInt(m -> computeNestingDepth(level, m)));
        return sorted;
    }

    public static void onPrePhysicsTick(ForgeSablePrePhysicsTickEvent event) {
        SubLevelPhysicsSystem physicsSystem = event.getPhysicsSystem();
        ServerLevel level = physicsSystem.getLevel();
        relinkLoadedCannons(level, physicsSystem);
        for (SableCannonMount mount : getSortedActiveMounts(level)) {
            BlockEntity be = mount.lb$asBlockEntity();
            if (be.isRemoved()) {
                continue;
            }
            SableCannonAttachment att = mount.lb$getSableCannon();
            if (att == null) {
                continue;
            }
            ServerSubLevel subLevel = att.resolveServerSubLevel(level);
            if (subLevel == null) {
                continue;
            }
            if (!isAnchorIntact(level, att)) {
                detachDestroyedCannon(level, mount, att);
                continue;
            }
            ensureConstraint(level, physicsSystem, mount, att, subLevel);
            pinPose(level, physicsSystem, mount, att, subLevel, true);
        }
    }

    public static void onPostPhysicsTick(ForgeSablePostPhysicsTickEvent event) {
        SubLevelPhysicsSystem physicsSystem = event.getPhysicsSystem();
        ServerLevel level = physicsSystem.getLevel();
        for (SableCannonMount mount : getSortedActiveMounts(level)) {
            BlockEntity be = mount.lb$asBlockEntity();
            if (be.isRemoved()) {
                continue;
            }
            SableCannonAttachment att = mount.lb$getSableCannon();
            if (att == null) {
                continue;
            }
            ServerSubLevel subLevel = att.resolveServerSubLevel(level);
            if (subLevel == null) {
                continue;
            }
            if (!isAnchorIntact(level, att)) {
                detachDestroyedCannon(level, mount, att);
                continue;
            }
            pinPose(level, physicsSystem, mount, att, subLevel, false);
        }
    }

    /**
     * Releases the mount's constraint and registration when the cannon anchor block has been destroyed
     * (e.g. shot off by enemy fire), allowing surviving blocks to fall freely as a dynamic Sable physics object.
     */
    public static void detachDestroyedCannon(ServerLevel level, SableCannonMount mount, SableCannonAttachment att) {
        ServerSubLevel sub = att.resolveServerSubLevel(level);
        if (sub != null) {
            CompoundTag userData = sub.getUserDataTag();
            if (userData != null && userData.getBoolean(SableCannonAttachment.NBT_KEY)) {
                userData.putBoolean("Detached", true);
                sub.setUserDataTag(userData);
            }
        }
        att.discardSeat(level);
        att.releaseConstraint();
        SableCannonRegistry.unregister(level, att.getSubLevelId());
        mount.lb$onCannonLost();
    }
}
