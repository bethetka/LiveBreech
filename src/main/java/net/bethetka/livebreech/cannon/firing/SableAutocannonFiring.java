package net.bethetka.livebreech.cannon.firing;

import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.entity.SableAutocannonSeatEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CreateBigCannons;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlockEntity;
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
            if (!att.isHandleAutocannon() || firePower > 0) {
                breech.setFireRate(firePower);
                att.setDisplayAutocannonRpm(breech.getActualFireRate());
                breech.notifyUpdate();
            }
        }
    }

    public static void tick(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        BlockPos breechPos = att.getPlotBreechPos();
        BlockState breechState = level.getBlockState(breechPos);
        if (!(level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech)) {
            att.discardSeat(level);
            return;
        }

        boolean isHandle = breechState.hasProperty(AutocannonBreechBlock.HANDLE)
                && breechState.getValue(AutocannonBreechBlock.HANDLE);
        if (isHandle != att.isHandleAutocannon()) {
            att.setHandleAutocannon(isHandle);
            if (!isHandle) {
                att.discardSeat(level);
            }
            mount.lb$syncToClients();
        }

        int rpm = breech.getActualFireRate();
        if (rpm != att.getDisplayAutocannonRpm()) {
            att.setDisplayAutocannonRpm(rpm);
        }

        if (isHandle) {
            tickManualControl(level, mount, att, subLevel, breech);
            return;
        }

        if (breech.canFire()) {
            fireShot(level, mount, att, subLevel, breech);
        }
    }

    private static void tickManualControl(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            AbstractAutocannonBreechBlockEntity breech
    ) {
        UUID seatId = att.getSeatEntityUuid();
        if (seatId == null) {
            return;
        }
        Entity entity = level.getEntity(seatId);
        if (!(entity instanceof SableAutocannonSeatEntity seat) || !seat.isAlive()) {
            att.setSeatEntityUuid(null);
            return;
        }

        LivingEntity controller = seat.getControllingPassenger();
        if (!(controller instanceof Player player)) {
            return;
        }

        // Aim cannon from controlling player (unless mounted on FixedCannonMount)
        if (!(mount.lb$asBlockEntity() instanceof FixedCannonMountBlockEntity)) {
            float maxDepress = mount.lb$getMaxDepression();
            float maxElevate = mount.lb$getMaxElevation();

            BlockPos assemblyPos = mount.lb$getAssemblyPos();
            SubLevel parent = Sable.HELPER.getContaining(level, assemblyPos);
            boolean onParentShip = parent != null && !parent.isRemoved()
                    && !parent.getUniqueId().equals(subLevel.getUniqueId());

            float desiredYaw;
            float desiredPitch;
            if (onParentShip) {
                Vec3 worldLook = player.getLookAngle();
                Vec3 localLook = parent.logicalPose().transformNormalInverse(worldLook).normalize();
                desiredYaw = (float) Math.toDegrees(Math.atan2(-localLook.x, localLook.z));
                desiredPitch = (float) Math.toDegrees(Math.asin(Mth.clamp(localLook.y, -1.0, 1.0)));
            } else {
                Direction dir = att.getInitialOrientation();
                desiredYaw = dir.getAxis().isHorizontal()
                        ? Mth.wrapDegrees(player.getYRot())
                        : Mth.wrapDegrees(player.getYRot() + 180.0f);
                desiredPitch = -player.getXRot();
            }

            desiredPitch = Mth.clamp(desiredPitch, -maxDepress, maxElevate);
            mount.lb$setTargetYaw(desiredYaw);
            mount.lb$setTargetPitch(desiredPitch);
            player.setYBodyRot(player.getYRot());
        }

        // Display fire rate HUD message just like vanilla CBC handle autocannons
        String key = "";
        ControlPitchContraption controllerBlock = mount.lb$asController();
        if (controllerBlock != null) {
            ResourceLocation loc = controllerBlock.getTypeId();
            if (loc != null) {
                key = "." + loc.getNamespace() + "." + loc.getPath();
            }
        }
        player.displayClientMessage(Component.translatable(
                "block." + CreateBigCannons.MOD_ID + ".cannon_carriage.hotbar.fireRate" + key,
                breech.getActualFireRate()), true);
    }

    public static boolean tryMountPlayer(ServerLevel level, BlockPos plotBreechPos, Player player) {
        SubLevel rawSub = Sable.HELPER.getContaining(level, plotBreechPos);
        if (!(rawSub instanceof ServerSubLevel subLevel) || subLevel.isRemoved()) {
            return false;
        }
        SableCannonMount mount = SableCannonRegistry.findBySubLevel(level, subLevel.getUniqueId());
        if (mount == null || mount.lb$getSableCannon() == null) {
            return false;
        }
        SableCannonAttachment att = mount.lb$getSableCannon();
        if (!att.getPlotBreechPos().equals(plotBreechPos)) {
            return false;
        }
        BlockState breechState = level.getBlockState(plotBreechPos);
        if (!(breechState.getBlock() instanceof AutocannonBreechBlock)
                || !breechState.getValue(AutocannonBreechBlock.HANDLE)) {
            return false;
        }

        // Ensure sensible default fire rate when manually operated without redstone
        if (level.getBlockEntity(plotBreechPos) instanceof AbstractAutocannonBreechBlockEntity breech
                && breech.getFireRate() <= 0) {
            breech.setFireRate(7);
            att.setDisplayAutocannonRpm(breech.getActualFireRate());
            breech.notifyUpdate();
        }

        att.setHandleAutocannon(true);

        SableAutocannonSeatEntity seat = null;
        if (att.getSeatEntityUuid() != null && level.getEntity(att.getSeatEntityUuid()) instanceof SableAutocannonSeatEntity existing && existing.isAlive()) {
            if (!existing.getPassengers().isEmpty()) {
                return false; // Already occupied
            }
            seat = existing;
        }

        if (seat == null) {
            seat = SableAutocannonSeatEntity.create(level, mount, att, subLevel);
            level.addFreshEntity(seat);
            att.setSeatEntityUuid(seat.getUUID());
        } else {
            seat.configure(mount, att);
        }

        // Align player look direction to cannon's current aim
        Vec3 localForward = new Vec3(att.getInitialOrientation().step());
        Vec3 worldForward = att.localDirToWorld(subLevel, localForward);
        float initYaw = (float) Math.toDegrees(Math.atan2(-worldForward.x, worldForward.z));
        float initPitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(worldForward.y, -1.0, 1.0)));
        player.setYRot(initYaw);
        player.setXRot(initPitch);
        player.yRotO = initYaw;
        player.xRotO = initPitch;

        return player.startRiding(seat, true);
    }

    public static void tryManualFire(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        BlockPos breechPos = att.getPlotBreechPos();
        if (!(level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech)) {
            return;
        }
        if (breech.getFireRate() <= 0) {
            breech.setFireRate(7);
            att.setDisplayAutocannonRpm(breech.getActualFireRate());
        }
        if (breech.canFire()) {
            fireShot(level, mount, att, subLevel, breech);
        }
    }

    public static void adjustManualFireRate(ServerLevel level, SableCannonAttachment att, int delta) {
        BlockPos breechPos = att.getPlotBreechPos();
        if (!(level.getBlockEntity(breechPos) instanceof AbstractAutocannonBreechBlockEntity breech)) {
            return;
        }
        int next = Mth.clamp(breech.getFireRate() + delta, 1, 15);
        breech.setFireRate(next);
        att.setDisplayAutocannonRpm(breech.getActualFireRate());
        breech.notifyUpdate();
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

        // Skip sending muzzle plume particles directly into the manual gunner's face
        Entity seatEntity = att.getSeatEntityUuid() != null ? level.getEntity(att.getSeatEntityUuid()) : null;
        Entity controllingPassenger = seatEntity != null ? seatEntity.getControllingPassenger() : null;

        Vec3 particleVel = vec1.scale(1.25);
        for (ServerPlayer player : level.players()) {
            if (player == controllingPassenger) {
                continue;
            }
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
