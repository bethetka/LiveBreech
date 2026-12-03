package com.cannontosable.cannon.firing;

import com.cannontosable.cannon.SableCannonAttachment;
import com.cannontosable.cannon.SableCannonMount;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannons.ItemCannonBehavior;
import rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock;
import rbasamoyai.createbigcannons.cannons.autocannon.IAutocannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AbstractAutocannonBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AutocannonBreechBlock;
import rbasamoyai.createbigcannons.cannons.autocannon.material.AutocannonMaterial;
import rbasamoyai.createbigcannons.cannons.autocannon.material.AutocannonMaterialProperties;
import rbasamoyai.createbigcannons.cannons.autocannon.recoil_spring.AutocannonRecoilSpringBlockEntity;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.effects.particles.plumes.AutocannonPlumeParticleData;
import rbasamoyai.createbigcannons.index.CBCAutocannonMaterials;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;
import rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile;
import rbasamoyai.createbigcannons.munitions.autocannon.AutocannonAmmoItem;
import rbasamoyai.createbigcannons.munitions.autocannon.AutocannonAmmoType;
import rbasamoyai.createbigcannons.munitions.autocannon.config.AutocannonProjectilePropertiesComponent;
import rbasamoyai.createbigcannons.utils.CBCUtils;
import rbasamoyai.ritchiesprojectilelib.RitchiesProjectileLib;

public final class SableAutocannonFiring {

    private SableAutocannonFiring() {
    }

    public static AutocannonMaterial resolveMaterial(SableCannonAttachment att) {
        AutocannonMaterial mat = att.getMaterialId() != null ? AutocannonMaterial.fromNameOrNull(att.getMaterialId()) : null;
        return mat != null ? mat : CBCAutocannonMaterials.CAST_IRON;
    }

    public static void onRedstoneUpdate(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            boolean togglePower,
            int firePower
    ) {
        att.setAutocannonFirePower(firePower);
        BlockPos breechPos = att.getPlotBreechPos();
        if (level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech) {
            breech.setFireRate(firePower);
            att.setDisplayAutocannonRpm(breech.getActualFireRate());
            breech.notifyUpdate();
        }
    }

    public static void tick(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        BlockPos breechPos = att.getPlotBreechPos();
        if (!(level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech)) {
            return;
        }
        int rpm = breech.getActualFireRate();
        if (rpm != att.getDisplayAutocannonRpm()) {
            att.setDisplayAutocannonRpm(rpm);
        }
        if (breech.canFire()) {
            fireShot(level, mount, att, subLevel, breech);
        }
    }

    public static void fireShot(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            AbstractAutocannonBreechBlockEntity breech
    ) {
        if (!breech.canFire()) {
            return;
        }
        ItemStack foundProjectile = breech.extractNextInput();
        if (!(foundProjectile.getItem() instanceof AutocannonAmmoItem round)) {
            return;
        }

        Direction dir = att.getInitialOrientation();
        BlockPos breechPos = att.getPlotBreechPos();
        BlockState breechState = level.getBlockState(breechPos);
        boolean isHandle = breechState.hasProperty(AutocannonBreechBlock.HANDLE) && breechState.getValue(AutocannonBreechBlock.HANDLE);

        Direction handleEjectDirection = switch (dir) {
            case DOWN -> Direction.SOUTH;
            case UP -> Direction.NORTH;
            default -> Direction.DOWN;
        };
        Direction ejectDir = isHandle ? handleEjectDirection : dir.getOpposite();
        Vec3 ejectPlotPos = Vec3.atCenterOf(breechPos.relative(ejectDir));
        Vec3 ejectWorldPos = att.plotToWorld(subLevel, ejectPlotPos);
        Vec3 ejectWorldDir = att.localDirToWorld(subLevel, new Vec3(ejectDir.getStepX(), ejectDir.getStepY(), ejectDir.getStepZ()));

        ItemStack ejectStack = round.getSpentItem(foundProjectile);
        if (!ejectStack.isEmpty()) {
            ItemEntity ejectEntity = new ItemEntity(level, ejectWorldPos.x, ejectWorldPos.y, ejectWorldPos.z, ejectStack);
            ejectEntity.setDeltaMovement(ejectWorldDir.scale(isHandle ? 0.1 : 0.5));
            ejectEntity.setPickUpDelay(20);
            level.addFreshEntity(ejectEntity);
        }

        AutocannonMaterial material = resolveMaterial(att);
        AutocannonMaterialProperties properties = material.properties();
        AutocannonProjectilePropertiesComponent roundProperties = round.getAutocannonProperties(foundProjectile);
        boolean canFail = !CBCConfigs.server().failure.disableAllFailure.get();

        float speed = properties.baseSpeed();
        float spread = properties.baseSpread();
        boolean canSquib = (roundProperties == null || roundProperties.canSquib()) && canFail;

        BlockPos currentPos = breechPos.relative(dir);
        BlockPos lastBarrelPos = breechPos;
        int barrelTravelled = 0;
        boolean squib = false;
        List<AutocannonRecoilSpringBlockEntity> recoilSprings = new ArrayList<>();

        while (level.getBlockEntity(currentPos) instanceof IAutocannonBlockEntity autocannon) {
            BlockState barrelState = level.getBlockState(currentPos);
            if (!(barrelState.getBlock() instanceof AutocannonBlock)) {
                break;
            }
            if (autocannon instanceof AutocannonRecoilSpringBlockEntity spring) {
                recoilSprings.add(spring);
            }
            ItemCannonBehavior behavior = autocannon.cannonBehavior();
            if (behavior.canLoadItem(foundProjectile)) {
                ++barrelTravelled;
                lastBarrelPos = currentPos;
                if (barrelTravelled <= properties.maxSpeedIncreases()) {
                    speed += properties.speedIncreasePerBarrel();
                }
                spread = Math.max(0.0f, spread - properties.spreadReductionPerBarrel());
                if (canSquib && barrelTravelled > properties.maxBarrelLength()) {
                    behavior.tryLoadingItem(foundProjectile);
                    ((BlockEntity) autocannon).setChanged();
                    if (autocannon instanceof com.simibubi.create.foundation.blockEntity.SmartBlockEntity sbe) {
                        sbe.notifyUpdate();
                    }
                    Vec3 squibPos = att.plotToWorld(subLevel, Vec3.atCenterOf(currentPos));
                    level.playSound(null, squibPos.x, squibPos.y, squibPos.z, barrelState.getSoundType().getBreakSound(), SoundSource.BLOCKS, 10.0f, 0.0f);
                    squib = true;
                    break;
                }
                if (!behavior.isConnectedTo(dir)) {
                    break;
                }
                currentPos = currentPos.relative(dir);
            } else {
                behavior.removeItem();
                if (canFail) {
                    Vec3 failurePoint = att.plotToWorld(subLevel, Vec3.atCenterOf(currentPos));
                    level.explode(null, failurePoint.x, failurePoint.y, failurePoint.z, 2, Level.ExplosionInteraction.NONE);
                    for (int i = 0; i < 10; ++i) {
                        level.removeBlock(currentPos.relative(dir, i), false);
                    }
                    return;
                }
                if (!behavior.isConnectedTo(dir)) {
                    break;
                }
                currentPos = currentPos.relative(dir);
            }
        }

        breech.handleFiring();
        breech.notifyUpdate();
        if (squib) {
            return;
        }

        for (AutocannonRecoilSpringBlockEntity spring : recoilSprings) {
            spring.handleFiring();
            spring.notifyUpdate();
        }

        Vec3 localDir = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        Vec3 vec1 = att.localDirToWorld(subLevel, localDir);
        Vec3 muzzlePlotPos = Vec3.atCenterOf(lastBarrelPos).add(localDir.scale(0.6));
        Vec3 spawnPos = att.plotToWorld(subLevel, muzzlePlotPos);

        float recoilMagnitude = properties.baseRecoil();
        boolean isTracer = CBCConfigs.server().munitions.allAutocannonProjectilesAreTracers.get() || round.isTracer(foundProjectile);

        AbstractAutocannonProjectile projectile = round.getAutocannonProjectile(foundProjectile, level);
        if (projectile != null) {
            projectile.setPos(spawnPos);
            projectile.setChargePower(barrelTravelled);
            projectile.setTracer(isTracer);
            projectile.setLifetime(properties.projectileLifetime());
            projectile.shoot(vec1.x, vec1.y, vec1.z, speed, spread);
            SableCannonFiringUtil.prepareProjectile(level, mount, subLevel, projectile);
            level.addFreshEntity(projectile);

            projectile.xRotO = projectile.getXRot();
            projectile.yRotO = projectile.getYRot();

            if (roundProperties != null) {
                recoilMagnitude += roundProperties.addedRecoil();
            }
        }

        recoilMagnitude *= CBCConfigs.server().cannons.autocannonRecoilScale.getF();
        SableCannonFiringUtil.applyParentRecoil(level, mount, vec1, recoilMagnitude);

        Vec3 particleVel = vec1.scale(1.25);
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, new AutocannonPlumeParticleData(1f), true, spawnPos.x, spawnPos.y, spawnPos.z, 0, particleVel.x, particleVel.y, particleVel.z, 1.0f);
        }

        if (round.getType() == AutocannonAmmoType.MACHINE_GUN) {
            CBCUtils.playBlastLikeSoundOnServer(level, spawnPos.x, spawnPos.y, spawnPos.z, CBCSoundEvents.FIRE_MACHINE_GUN.getMainEvent(),
                    SoundSource.BLOCKS, 10, 0.75f, 3f);
        } else {
            CBCUtils.playBlastLikeSoundOnServer(level, spawnPos.x, spawnPos.y, spawnPos.z, CBCSoundEvents.FIRE_AUTOCANNON.getMainEvent(),
                    SoundSource.BLOCKS, 12, 1, 5f);
        }

        if (projectile != null && CBCConfigs.server().munitions.projectilesCanChunkload.get()) {
            ChunkPos cpos1 = new ChunkPos(BlockPos.containing(projectile.position()));
            RitchiesProjectileLib.queueForceLoad(level, cpos1.x, cpos1.z);
        }
    }
}
