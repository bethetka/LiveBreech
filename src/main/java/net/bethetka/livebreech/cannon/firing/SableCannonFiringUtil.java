package net.bethetka.livebreech.cannon.firing;

import net.bethetka.livebreech.cannon.ProjectileSubLevelIgnore;
import net.bethetka.livebreech.cannon.SableCannonMount;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.compat.sable.SableCompat;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

public final class SableCannonFiringUtil {

    private SableCannonFiringUtil() {
    }

    /**
     * Configures a freshly spawned projectile so it cannot clip its own cannon SubLevel on initial ticks
     * and optionally inherits the linear velocity of a moving parent ship SubLevel.
     */
    public static void prepareProjectile(
            ServerLevel level,
            SableCannonMount mount,
            ServerSubLevel cannonSubLevel,
            AbstractCannonProjectile projectile
    ) {
        if (projectile instanceof ProjectileSubLevelIgnore ignorer) {
            ignorer.lb$setIgnoredSubLevel(cannonSubLevel.getUniqueId(), 2);
        }

        if (CBCConfigs.server().compat.sableProjectilesInheritPhysicsObjectVelocity.get()) {
            BlockPos mountPos = mount.lb$asBlockEntity().getBlockPos();
            SubLevel parent = Sable.HELPER.getContaining(level, mountPos);
            if (parent != null && !parent.isRemoved() && !parent.getUniqueId().equals(cannonSubLevel.getUniqueId())) {
                Vec3 shipVel = Sable.HELPER.getVelocity(level, Vec3.atCenterOf(mountPos)).scale(0.05);
                if (shipVel.lengthSqr() > 1e-8) {
                    Vec3 nextVel = projectile.getDeltaMovement().add(shipVel);
                    projectile.setDeltaMovement(nextVel);
                    double horiz = nextVel.horizontalDistance();
                    projectile.setYRot((float) (Mth.atan2(nextVel.x, nextVel.z) * (180.0 / Math.PI)));
                    projectile.setXRot((float) (Mth.atan2(nextVel.y, horiz) * (180.0 / Math.PI)));
                }
            }
        }
    }

    /**
     * Applies cannon firing recoil to a parent Sable ship SubLevel (if the mount sits on one).
     */
    public static void applyParentRecoil(ServerLevel level, SableCannonMount mount, Vec3 worldDir, float recoilMagnitude) {
        if (recoilMagnitude <= 0.0f) {
            return;
        }
        BlockPos mountPos = mount.lb$asBlockEntity().getBlockPos();
        SubLevel parent = Sable.HELPER.getContaining(level, mountPos);
        if (parent == null || parent.isRemoved()) {
            return;
        }
        Vec3 worldRecoil = worldDir.scale(-recoilMagnitude);
        Vec3 localRecoil = parent.logicalPose().transformNormalInverse(worldRecoil);
        SableCompat.recoilCannon(level, Vec3.atCenterOf(mountPos), localRecoil);
    }
}
