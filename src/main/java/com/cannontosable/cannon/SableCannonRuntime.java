package com.cannontosable.cannon;

import com.cannontosable.cannon.firing.SableAutocannonFiring;
import com.cannontosable.cannon.firing.SableBigCannonFiring;
import com.simibubi.create.foundation.utility.CreateLang;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.ExtendsCannonMount;
import rbasamoyai.createbigcannons.cannon_control.config.CannonMountPropertiesHandler;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AbstractAutocannonBreechBlockEntity;
import rbasamoyai.createbigcannons.config.CBCConfigs;

/**
 * Shared server/client runtime helpers invoked by CannonMount, FixedCannonMount, and CompactCannonMount mixins.
 */
public class SableCannonRuntime {

    private static final int MISSING_GRACE_TICKS = 40;

    public static void tickMount(ServerLevel level, SableCannonMount mount) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        if (att == null) {
            return;
        }

        // Keep mount registered in case this is the first tick after loading from disk
        SableCannonRegistry.register(level, att.getSubLevelId(), mount);

        ServerSubLevel subLevel = att.resolveServerSubLevel(level);
        if (subLevel == null) {
            if (att.isWaitingToLoad(level)) {
                att.resetMissingTicks();
                return;
            }
            att.incrementMissingTicks();
            if (att.getMissingTicks() >= MISSING_GRACE_TICKS) {
                SableCannonPhysicsController.detachDestroyedCannon(level, mount, att);
            }
            return;
        }

        att.resetMissingTicks();

        if (!SableCannonPhysicsController.isAnchorIntact(level, att)) {
            SableCannonPhysicsController.detachDestroyedCannon(level, mount, att);
            return;
        }

        SubLevelPhysicsSystem physicsSystem = SubLevelPhysicsSystem.get(level);
        if (physicsSystem != null) {
            SableCannonPhysicsController.ensureConstraint(level, physicsSystem, mount, att, subLevel);
            SableCannonPhysicsController.pinPose(level, physicsSystem, mount, att, subLevel, true);
        }

        switch (att.getKind()) {
            case BIG_CANNON -> SableBigCannonFiring.tick(level, mount, att, subLevel);
            case AUTOCANNON -> SableAutocannonFiring.tick(level, mount, att, subLevel);
            case MEDIUM_CANNON -> SableMediumCannonBridge.tickMediumCannon(level, mount, att, subLevel);
        }
    }

    public static void onRedstoneUpdate(ServerLevel level, SableCannonMount mount, boolean togglePower, int firePower) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        if (att == null) {
            return;
        }
        ServerSubLevel subLevel = att.resolveServerSubLevel(level);
        if (subLevel == null) {
            return;
        }
        switch (att.getKind()) {
            case BIG_CANNON -> SableBigCannonFiring.onRedstoneUpdate(level, mount, att, subLevel, togglePower, firePower);
            case AUTOCANNON -> SableAutocannonFiring.onRedstoneUpdate(level, mount, att, subLevel, togglePower, firePower);
            case MEDIUM_CANNON -> SableMediumCannonBridge.onMediumCannonRedstoneUpdate(level, mount, att, subLevel, togglePower, firePower);
        }
    }

    public static float getMaxDepression(SableCannonMount mount) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        if (att == null) {
            return 90.0f;
        }
        BlockEntity be = mount.cts$asBlockEntity();
        return CannonMountPropertiesHandler.getProperties(be, att.getCannonContraptionType()).maximumDepression(be);
    }

    public static float getMaxElevation(SableCannonMount mount) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        if (att == null) {
            return 90.0f;
        }
        BlockEntity be = mount.cts$asBlockEntity();
        return CannonMountPropertiesHandler.getProperties(be, att.getCannonContraptionType()).maximumElevation(be);
    }

    public static Vec3 getInteractionLocation(SableCannonMount mount) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        Level level = mount.cts$getLevel();
        if (att == null || level == null) {
            return Vec3.atCenterOf(mount.cts$asBlockEntity().getBlockPos());
        }
        SubLevel subLevel = att.resolveSubLevel(level);
        if (subLevel == null) {
            return Vec3.atCenterOf(mount.cts$getAssemblyPos());
        }
        BlockPos breechPos = att.getPlotBreechPos();
        return att.plotToWorld(subLevel, Vec3.atCenterOf(breechPos));
    }

    @Nullable
    public static IItemHandler getItemHandler(SableCannonMount mount, @Nullable Direction side) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        Level level = mount.cts$getLevel();
        if (att == null || level == null) {
            return null;
        }
        SubLevel subLevel = att.resolveSubLevel(level);
        if (subLevel == null) {
            return null;
        }
        return switch (att.getKind()) {
            case AUTOCANNON -> {
                BlockPos breechPos = att.getPlotBreechPos();
                if (level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech) {
                    yield level.getCapability(Capabilities.ItemHandler.BLOCK, breechPos, null);
                }
                yield null;
            }
            case MEDIUM_CANNON -> SableMediumCannonBridge.getMediumCannonItemHandler(level, att);
            case BIG_CANNON -> null;
        };
    }

    public static void addGoggleTooltip(List<Component> tooltip, SableCannonMount mount) {
        SableCannonAttachment att = mount.cts$getSableCannon();
        if (att == null) {
            return;
        }
        float pitch = mount.cts$getTargetPitch();
        if (Math.abs(pitch) < 1e-1f) {
            pitch = 0;
        }
        String precision = CBCConfigs.client().cannonMountAngleGoggleTooltipPrecision.get().toString();
        float rawYaw = mount.cts$getTargetYaw();
        float yaw = CBCConfigs.client().use180180RangeForYaw.get()
                ? Mth.wrapDegrees(rawYaw)
                : Mth.positiveModulo(rawYaw, 360.0f);
        String format = "%." + precision + "f\u00ba";

        CreateLang.builder().add(ExtendsCannonMount.cannonYawComponent.copy().withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(format, yaw)).withStyle(ChatFormatting.WHITE)))
                .forGoggles(tooltip);
        CreateLang.builder().add(ExtendsCannonMount.cannonPitchComponent.copy().withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(format, Mth.wrapDegrees(pitch))).withStyle(ChatFormatting.WHITE)))
                .forGoggles(tooltip);

        if (att.getKind() == SableCannonKind.BIG_CANNON) {
            CreateLang.builder().add(ExtendsCannonMount.bigCannonStrengthComponent.copy().withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable(ExtendsCannonMount.bigCannonStrengthValueKey, att.getDisplayMaxSafeCharges()).withStyle(ChatFormatting.WHITE)))
                    .forGoggles(tooltip);
        } else if (att.getKind() == SableCannonKind.AUTOCANNON) {
            CreateLang.builder().add(ExtendsCannonMount.autocannonRPMComponent.copy().withStyle(ChatFormatting.GRAY)
                            .append(Component.translatable(ExtendsCannonMount.autocannonRPMValueKey, att.getDisplayAutocannonRpm()).withStyle(ChatFormatting.WHITE)))
                    .forGoggles(tooltip);
        }
    }
}
