package net.bethetka.livebreech.cannon.firing;

import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import com.google.common.collect.ImmutableList;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.CBCTags;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBehavior;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.BigCannonBreechStrengthHandler;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.cannons.big_cannons.material.BigCannonMaterial;
import rbasamoyai.createbigcannons.cannons.big_cannons.material.BigCannonMaterialProperties;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.crafting.casting.CannonCastShape;
import rbasamoyai.createbigcannons.effects.particles.explosions.CannonBlastWaveEffectParticleData;
import rbasamoyai.createbigcannons.effects.particles.plumes.BigCannonPlumeParticleData;
import rbasamoyai.createbigcannons.effects.particles.plumes.DropMortarPlumeParticleData;
import rbasamoyai.createbigcannons.index.CBCBigCannonMaterials;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;
import rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.DropMortarMunition;
import rbasamoyai.createbigcannons.munitions.big_cannon.DropMortarProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.config.DropMortarProjectilePropertiesComponent;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCannonPropellantBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.IntegratedPropellantProjectile;
import rbasamoyai.createbigcannons.munitions.config.BigCannonPropellantCompatibilities;
import rbasamoyai.createbigcannons.munitions.config.BigCannonPropellantCompatibilityHandler;
import rbasamoyai.createbigcannons.utils.CBCRegistryUtils;
import rbasamoyai.ritchiesprojectilelib.RitchiesProjectileLib;

public final class SableBigCannonFiring {

    private SableBigCannonFiring() {
    }

    public static void tick(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        if (att.isDropMortar() && att.getMortarDelay() > 0) {
            int next = att.getMortarDelay() - 1;
            att.setMortarDelay(next);
            if (next == 0) {
                actuallyFireDropMortar(level, mount, att, subLevel);
            }
        }
    }

    public static void onRedstoneUpdate(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            boolean togglePower,
            int firePower
    ) {
        if (!togglePower || firePower <= 0) {
            return;
        }
        fireShot(level, mount, att, subLevel);
    }

    public static BigCannonMaterial resolveMaterial(SableCannonAttachment att) {
        BigCannonMaterial mat = att.getMaterialId() != null ? BigCannonMaterial.fromNameOrNull(att.getMaterialId()) : null;
        return mat != null ? mat : CBCBigCannonMaterials.CAST_IRON;
    }

    public static int getMaxSafeCharges(ServerLevel level, SableCannonAttachment att) {
        BigCannonMaterial material = resolveMaterial(att);
        BigCannonMaterialProperties properties = material.properties();
        BlockPos breechPos = att.getPlotBreechPos();
        BlockState breechState = level.getBlockState(breechPos);
        if (!(breechState.getBlock() instanceof BigCannonBlock)) {
            return 0;
        }
        int materialStrength = properties.maxSafePropellantStress();
        int maxSafeCharges = Math.min(materialStrength, BigCannonBreechStrengthHandler.getStrength(breechState.getBlock(), materialStrength));
        if (att.hasWeldedPenalty()) {
            maxSafeCharges -= properties.weldStressPenalty();
        }
        return Math.max(maxSafeCharges, 0);
    }

    public static boolean isDropMortar(Level level, SableCannonAttachment att) {
        BlockState breechState = level.getBlockState(att.getPlotBreechPos());
        return breechState.getBlock() instanceof BigCannonBlock cblock
                && cblock.getCannonShape() == CannonCastShape.DROP_MORTAR_END;
    }

    public static boolean tryDroppingMortarRound(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel, ItemStack stack) {
        if (!isDropMortar(level, att) || !att.getCachedMortarRound().isEmpty()
                || !(Block.byItem(stack.getItem()) instanceof DropMortarMunition)) {
            return false;
        }
        Direction dir = att.getInitialOrientation();
        BlockPos currentPos = att.getPlotStartPos();
        while (level.getBlockEntity(currentPos) instanceof IBigCannonBlockEntity cbe) {
            if (!cbe.cannonBehavior().block().state().isAir()) {
                return false;
            }
            if (!cbe.cannonBehavior().isConnectedTo(dir)) {
                break;
            }
            currentPos = currentPos.relative(dir);
        }
        ItemStack copy = stack.copy();
        copy.setCount(1);
        att.setCachedMortarRound(copy);
        int delay = CBCConfigs.server().cannons.dropMortarDelay.get();
        att.setMortarDelay(delay);
        if (delay <= 0) {
            actuallyFireDropMortar(level, mount, att, subLevel);
        }
        return true;
    }

    public static void actuallyFireDropMortar(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        ItemStack stack = att.getCachedMortarRound();
        att.setCachedMortarRound(ItemStack.EMPTY);
        if (stack.isEmpty() || !(Block.byItem(stack.getItem()) instanceof DropMortarMunition<?> munition)) {
            return;
        }

        Direction dir = att.getInitialOrientation();
        BlockPos currentPos = att.getPlotStartPos();
        BlockPos lastBarrelPos = currentPos;
        while (level.getBlockEntity(currentPos) instanceof IBigCannonBlockEntity cbe) {
            if (!cbe.cannonBehavior().block().state().isAir()) {
                return;
            }
            lastBarrelPos = currentPos;
            if (!cbe.cannonBehavior().isConnectedTo(dir)) {
                break;
            }
            currentPos = currentPos.relative(dir);
        }

        AbstractBigCannonProjectile projectile = munition.getDropMortarProjectile(level, stack);
        DropMortarProjectilePropertiesComponent properties = ((DropMortarProjectile) projectile).getDropMortarProperties().dropMortarProperties();
        float recoilMagnitude = properties.mortarRecoil();
        float power = properties.mortarPower();
        float spread = properties.mortarSpread();

        Vec3 localDir = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        Vec3 vec = att.localDirToWorld(subLevel, localDir);
        Vec3 muzzlePlotPos = Vec3.atCenterOf(lastBarrelPos).add(localDir.scale(0.5));
        Vec3 spawnPos = att.plotToWorld(subLevel, muzzlePlotPos);

        projectile.setPos(spawnPos);
        projectile.setChargePower(power);
        projectile.shoot(vec.x, vec.y, vec.z, power, spread);
        SableCannonFiringUtil.prepareProjectile(level, mount, subLevel, projectile);
        level.addFreshEntity(projectile);

        projectile.xRotO = projectile.getXRot();
        projectile.yRotO = projectile.getYRot();

        recoilMagnitude *= CBCConfigs.server().cannons.bigCannonRecoilScale.getF();
        SableCannonFiringUtil.applyParentRecoil(level, mount, vec, recoilMagnitude);

        Vec3 plumePos = spawnPos.add(vec.scale(0.5));
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, new DropMortarPlumeParticleData(1f), true, plumePos.x, plumePos.y, plumePos.z, 0, vec.x, vec.y, vec.z, 1.0f);
        }
        CBCSoundEvents.FIRE_DROP_MORTAR.playOnServer(level, BlockPos.containing(spawnPos), 4, level.getRandom().nextFloat() * 0.05f + 0.97f);
        att.setHasFired(true);
    }

    public static void fireShot(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        Direction dir = att.getInitialOrientation();
        BlockPos breechPos = att.getPlotBreechPos();
        BlockState breechState = level.getBlockState(breechPos);
        if (!(breechState.getBlock() instanceof BigCannonBlock breechBlock)) {
            // Breech was destroyed (e.g. shot off)
            return;
        }
        BlockEntity breechBE = level.getBlockEntity(breechPos);
        if (breechBE instanceof QuickfiringBreechBlockEntity qfbreech && qfbreech.getOpenProgress() > 0) {
            return;
        }
        // Prevent firing while a Sliding Breech or Screw Breech is open on the SubLevel!
        if (breechBlock.getOpeningType(level, breechState, breechPos) == BigCannonEnd.OPEN) {
            return;
        }
        if (isDropMortar(level, att)) {
            return;
        }

        BigCannonMaterial material = resolveMaterial(att);
        BigCannonMaterialProperties matProps = material.properties();
        RandomSource rand = level.getRandom();
        BlockPos currentPos = att.getPlotStartPos();
        BlockPos lastBarrelPos = breechPos;

        int count = 0;
        int maxSafeCharges = getMaxSafeCharges(level, att);
        boolean canFail = !CBCConfigs.server().failure.disableAllFailure.get();
        float spreadSub = matProps.spreadReductionPerBarrel();
        float minimumSpread = matProps.minimumSpread();
        boolean airGapPresent = false;

        PropellantContext propelCtx = new PropellantContext();
        List<StructureBlockInfo> projectileBlocks = new ArrayList<>();
        AbstractBigCannonProjectile projectile = null;
        BlockPos assemblyPos = null;
        HolderLookup.Provider registries = level.registryAccess();

        while (level.getBlockEntity(currentPos) instanceof IBigCannonBlockEntity cbe) {
            BlockState cannonState = level.getBlockState(currentPos);
            if (!(cannonState.getBlock() instanceof BigCannonBlock cannonBlock)) {
                break;
            }
            lastBarrelPos = currentPos;
            BigCannonBehavior behavior = cbe.cannonBehavior();
            StructureBlockInfo containedBlockInfo = behavior.block();
            StructureBlockInfo cannonInfo = new StructureBlockInfo(currentPos, cannonState, null);
            Block block = containedBlockInfo.state().getBlock();

            if (containedBlockInfo.state().isAir()) {
                if (count == 0) {
                    return;
                }
                if (projectile == null) {
                    if (projectileBlocks.isEmpty()) {
                        airGapPresent = true;
                        propelCtx.chargesUsed = Math.max(propelCtx.chargesUsed - 1, 0);
                    } else if (canFail) {
                        fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                        return;
                    }
                } else {
                    ++propelCtx.barrelTravelled;
                    if (cannonState.is(CBCTags.CBCBlockTags.REDUCES_SPREAD)) {
                        propelCtx.spread = Math.max(propelCtx.spread - spreadSub, minimumSpread);
                    }
                    if (canFail && projectile.canSquib() && matProps.mayGetStuck(propelCtx.chargesUsed, propelCtx.barrelTravelled) && rollSquib(rand)) {
                        squibBlocks(level, currentPos, dir, projectileBlocks);
                        Vec3 squibPos = att.plotToWorld(subLevel, Vec3.atCenterOf(currentPos.relative(dir)));
                        level.playSound(null, squibPos.x, squibPos.y, squibPos.z, cannonState.getSoundType().getBreakSound(), SoundSource.BLOCKS, 10.0f, 0.0f);
                        return;
                    }
                }
            } else if (block instanceof BigCannonPropellantBlock cpropel && !(block instanceof ProjectileBlock)) {
                if (count == 0 && !cpropel.canBeIgnited(containedBlockInfo, dir)) {
                    return;
                }
                if (!propelCtx.addPropellant(cpropel, containedBlockInfo, dir) && canFail) {
                    fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                }
                consumeBlock(behavior, cpropel::consumePropellant);
                if (canFail && (!cbe.blockCanHandle(cannonInfo) && rollBarrelBurst(rand)
                        || propelCtx.stress > maxSafeCharges && rollOverloadBurst(rand))) {
                    fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                }
                if (airGapPresent && canFail && rollFailToIgnite(rand)) {
                    Vec3 failIgnitePos = att.plotToWorld(subLevel, Vec3.atCenterOf(currentPos.relative(dir)));
                    level.playSound(null, failIgnitePos.x, failIgnitePos.y, failIgnitePos.z, cannonState.getSoundType().getBreakSound(), SoundSource.BLOCKS, 5.0f, 0.0f);
                    return;
                }
                airGapPresent = false;
            } else if (block instanceof ProjectileBlock<?> projBlock && projectile == null) {
                if (canFail && airGapPresent && rollFailToIgnite(rand)) {
                    Vec3 failIgnitePos = att.plotToWorld(subLevel, Vec3.atCenterOf(currentPos.relative(dir)));
                    level.playSound(null, failIgnitePos.x, failIgnitePos.y, failIgnitePos.z, cannonState.getSoundType().getBreakSound(), SoundSource.BLOCKS, 5.0f, 0.0f);
                    return;
                }
                projectileBlocks.add(containedBlockInfo);
                if (assemblyPos == null) {
                    assemblyPos = currentPos.immutable();
                }

                List<StructureBlockInfo> copy = ImmutableList.copyOf(projectileBlocks);
                for (ListIterator<StructureBlockInfo> projIter = projectileBlocks.listIterator(); projIter.hasNext(); ) {
                    int i = projIter.nextIndex();
                    StructureBlockInfo projInfo = projIter.next();
                    if (projInfo.state().getBlock() instanceof ProjectileBlock<?> cproj1 && cproj1.isValidAddition(copy, projInfo, i, dir)) {
                        continue;
                    }
                    if (canFail) {
                        fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    }
                    return;
                }
                consumeBlock(behavior, BigCannonBehavior::removeBlock);
                if (cannonState.is(CBCTags.CBCBlockTags.REDUCES_SPREAD)) {
                    propelCtx.spread = Math.max(propelCtx.spread - spreadSub, minimumSpread);
                }
                if (projBlock.isComplete(projectileBlocks, dir)) {
                    projectile = projBlock.getProjectile(level, projectileBlocks);
                    propelCtx.chargesUsed += projectile.addedChargePower();
                    if (propelCtx.chargesUsed <= 0 || (canFail && propelCtx.chargesUsed < projectile.minimumChargePower())) {
                        squibBlocks(level, assemblyPos, dir, projectileBlocks);
                        return;
                    }
                }
                airGapPresent = false;
            } else {
                if (canFail) {
                    fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                } else {
                    consumeBlock(behavior, BigCannonBehavior::removeBlock);
                }
            }

            boolean connectedForward = behavior.isConnectedTo(dir);
            currentPos = currentPos.relative(dir);
            if (cannonBlock.getOpeningType(level, cannonState, lastBarrelPos) == BigCannonEnd.OPEN) {
                ++count;
            }
            if (!connectedForward) {
                break;
            }
        }

        // Handle multi-block projectile protruding past the muzzle
        if (projectile == null && !projectileBlocks.isEmpty()) {
            StructureBlockInfo info = projectileBlocks.get(0);
            if (!(info.state().getBlock() instanceof ProjectileBlock<?> projBlock)) {
                if (canFail) fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                return;
            }
            int remaining = projBlock.getExpectedSize() - projectileBlocks.size();
            if (remaining < 1) {
                if (canFail) fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                return;
            }
            for (int i = 0; i < remaining; ++i) {
                BlockState addState = level.getBlockState(currentPos);
                if (addState.isAir()) {
                    if (canFail) fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                }
                BlockEntity addBe = level.getBlockEntity(currentPos);
                CompoundTag addTag = addBe != null ? addBe.saveWithFullMetadata(registries) : null;
                StructureBlockInfo additionalInfo = new StructureBlockInfo(currentPos, addState, addTag);
                level.removeBlock(currentPos, false);
                projectileBlocks.add(additionalInfo);

                List<StructureBlockInfo> copy = ImmutableList.copyOf(projectileBlocks);
                for (ListIterator<StructureBlockInfo> projIter = projectileBlocks.listIterator(); projIter.hasNext(); ) {
                    int j = projIter.nextIndex();
                    StructureBlockInfo projInfo = projIter.next();
                    if (projInfo.state().getBlock() instanceof ProjectileBlock<?> cproj1 && cproj1.isValidAddition(copy, projInfo, j, dir)) {
                        continue;
                    }
                    if (canFail) fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                }
                currentPos = currentPos.relative(dir);
            }
            assemblyPos = currentPos.immutable().relative(dir.getOpposite());
            if (projBlock.isComplete(projectileBlocks, dir)) {
                projectile = projBlock.getProjectile(level, projectileBlocks);
                propelCtx.chargesUsed += projectile.addedChargePower();
                if (propelCtx.chargesUsed <= 0 || (canFail && propelCtx.chargesUsed < projectile.minimumChargePower())) {
                    squibBlocks(level, assemblyPos, dir, projectileBlocks);
                    return;
                }
            } else if (canFail) {
                fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                return;
            }
        }

        Vec3 localDir = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        Vec3 vec = att.localDirToWorld(subLevel, localDir);
        Vec3 muzzlePlotPos = Vec3.atCenterOf(lastBarrelPos).add(localDir.scale(0.6));
        Vec3 spawnPos = att.plotToWorld(subLevel, muzzlePlotPos);

        if (propelCtx.chargesUsed < minimumSpread) {
            propelCtx.chargesUsed = minimumSpread;
        }

        float recoilMagnitude = 0;

        if (projectile != null) {
            if (projectile instanceof IntegratedPropellantProjectile integPropel && !projectileBlocks.isEmpty()) {
                if (!propelCtx.addIntegratedPropellant(integPropel, projectileBlocks.get(0), dir) && canFail) {
                    fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                    return;
                }
            }
            BlockState muzzleObstructState = level.getBlockState(currentPos);
            if (canFail && !muzzleObstructState.isAir()) {
                fail(currentPos, level, mount, att, subLevel, (int) propelCtx.chargesUsed);
                return;
            }
            projectile.setPos(spawnPos);
            projectile.setChargePower(propelCtx.chargesUsed);
            projectile.shoot(vec.x, vec.y, vec.z, propelCtx.chargesUsed, propelCtx.spread);
            SableCannonFiringUtil.prepareProjectile(level, mount, subLevel, projectile);
            level.addFreshEntity(projectile);

            projectile.xRotO = projectile.getXRot();
            projectile.yRotO = projectile.getYRot();

            recoilMagnitude += projectile.addedRecoil();
        }

        recoilMagnitude += propelCtx.recoil;
        recoilMagnitude *= CBCConfigs.server().cannons.bigCannonRecoilScale.getF();
        SableCannonFiringUtil.applyParentRecoil(level, mount, vec, recoilMagnitude);

        att.setHasFired(true);

        float soundPower = Mth.clamp(propelCtx.chargesUsed / 16f, 0, 1);
        float tone = 2 + soundPower * -8 + level.random.nextFloat() * 4f - 2f;
        float pitch = (float) Mth.clamp(Math.pow(2, tone / 12f), 0, 2);
        double shakeDistance = propelCtx.chargesUsed * CBCConfigs.server().cannons.bigCannonBlastDistanceMultiplier.getF();
        float volume = 10 + soundPower * 30;
        Vec3 plumePos = spawnPos;
        propelCtx.smokeScale = Math.max(1, propelCtx.smokeScale);

        BigCannonPlumeParticleData plumeParticle = new BigCannonPlumeParticleData(propelCtx.smokeScale, propelCtx.chargesUsed, 10);
        CannonBlastWaveEffectParticleData blastEffect = new CannonBlastWaveEffectParticleData(
                shakeDistance,
                CBCRegistryUtils.getSoundEventRegistry().wrapAsHolder(CBCSoundEvents.FIRE_BIG_CANNON.getMainEvent()),
                SoundSource.BLOCKS,
                volume,
                pitch,
                2,
                propelCtx.chargesUsed
        );
        Packet<?> blastWavePacket = new ClientboundLevelParticlesPacket(blastEffect, true, plumePos.x, plumePos.y, plumePos.z, 0, 0, 0, 1, 0);

        double blastDistSqr = volume * volume * 256 * 1.21;
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, plumeParticle, true, plumePos.x, plumePos.y, plumePos.z, 0, vec.x, vec.y, vec.z, 1.0f);
            if (player.distanceToSqr(plumePos.x, plumePos.y, plumePos.z) < blastDistSqr) {
                player.connection.send(blastWavePacket);
            }
        }

        if (projectile != null && CBCConfigs.server().munitions.projectilesCanChunkload.get()) {
            ChunkPos cpos1 = new ChunkPos(BlockPos.containing(projectile.position()));
            RitchiesProjectileLib.queueForceLoad(level, cpos1.x, cpos1.z);
        }
    }

    private static void consumeBlock(BigCannonBehavior behavior, Consumer<BigCannonBehavior> action) {
        action.accept(behavior);
        behavior.blockEntity.notifyUpdate();
    }

    private static void squibBlocks(ServerLevel level, BlockPos currentPos, Direction dir, List<StructureBlockInfo> projectileBlocks) {
        for (int i = 0; i < projectileBlocks.size(); ++i) {
            BlockPos pos = currentPos.relative(dir, i);
            StructureBlockInfo projBlock = projectileBlocks.get(i);
            if (level.getBlockEntity(pos) instanceof IBigCannonBlockEntity cbe1) {
                cbe1.cannonBehavior().loadBlock(projBlock);
                cbe1.cannonBehavior().blockEntity.notifyUpdate();
            } else {
                level.setBlock(pos, projBlock.state(), Block.UPDATE_ALL);
                BlockEntity be = level.getBlockEntity(pos);
                if (be != null && projBlock.nbt() != null) {
                    CompoundTag tag = projBlock.nbt().copy();
                    tag.putInt("x", pos.getX());
                    tag.putInt("y", pos.getY());
                    tag.putInt("z", pos.getZ());
                    be.loadWithComponents(tag, level.registryAccess());
                }
            }
        }
    }

    private static void fail(
            BlockPos plotPos,
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel,
            int charges
    ) {
        Vec3 failurePoint = att.plotToWorld(subLevel, Vec3.atCenterOf(plotPos));
        float failScale = CBCConfigs.server().failure.failureExplosionPower.getF();
        BigCannonMaterial material = resolveMaterial(att);
        Direction dir = att.getInitialOrientation();

        if (material.properties().failureMode() == BigCannonMaterialProperties.FailureMode.RUPTURE) {
            int failInt = Mth.ceil(failScale);
            BlockPos startPos = plotPos.relative(dir.getOpposite(), failInt);
            for (int i = 0; i < failInt * 2 + 1; ++i) {
                BlockPos pos = startPos.relative(dir, i);
                level.removeBlock(pos, false);
            }
            level.explode(null, failurePoint.x, failurePoint.y, failurePoint.z, 2 * failScale + 1, Level.ExplosionInteraction.NONE);
        } else {
            subLevel.getPlot().destroyAllBlocks();
            float power = (float) charges * failScale;
            level.explode(null, failurePoint.x, failurePoint.y, failurePoint.z, power, Level.ExplosionInteraction.BLOCK);
        }
    }

    private static boolean rollSquib(RandomSource random) {
        float f = CBCConfigs.server().failure.squibChance.getF();
        return f != 0 && random.nextFloat() <= f;
    }

    private static boolean rollBarrelBurst(RandomSource random) {
        float f = CBCConfigs.server().failure.barrelChargeBurstChance.getF();
        return f != 0 && random.nextFloat() <= f;
    }

    private static boolean rollOverloadBurst(RandomSource random) {
        float f = CBCConfigs.server().failure.overloadBurstChance.getF();
        return f != 0 && random.nextFloat() <= f;
    }

    private static boolean rollFailToIgnite(RandomSource random) {
        float f = CBCConfigs.server().failure.interruptedIgnitionChance.getF();
        return f != 0 && random.nextFloat() <= f;
    }

    private static final class PropellantContext {
        float chargesUsed = 0;
        float recoil = 0;
        float stress = 0;
        float smokeScale = 0;
        int barrelTravelled = 0;
        float spread = 0.0f;
        final List<StructureBlockInfo> propellantBlocks = new ArrayList<>();

        boolean addPropellant(BigCannonPropellantBlock propellant, StructureBlockInfo info, Direction initialOrientation) {
            this.propellantBlocks.add(info);
            if (!safeLoad(ImmutableList.copyOf(this.propellantBlocks), initialOrientation)) {
                return false;
            }
            float power = Math.max(0, propellant.getChargePower(info));
            this.chargesUsed += power;
            this.smokeScale += power;
            this.recoil = Math.max(0, propellant.getRecoil(info));
            this.stress += propellant.getStressOnCannon(info);
            this.spread += propellant.getSpread(info);
            return true;
        }

        boolean addIntegratedPropellant(IntegratedPropellantProjectile propellant, StructureBlockInfo firstInfo, Direction initialOrientation) {
            List<StructureBlockInfo> copy = ImmutableList.<StructureBlockInfo>builder()
                    .addAll(this.propellantBlocks)
                    .add(firstInfo)
                    .build();
            if (!safeLoad(copy, initialOrientation)) {
                return false;
            }
            float power = Math.max(0, propellant.getChargePower());
            this.chargesUsed += power;
            this.smokeScale += power;
            this.stress += propellant.getStressOnCannon();
            this.spread += propellant.getSpread();
            return true;
        }

        static boolean safeLoad(List<StructureBlockInfo> propellant, Direction orientation) {
            Map<Block, Integer> allowedCounts = new HashMap<>();
            Set<Block> foundBlocks = new HashSet<>();
            for (ListIterator<StructureBlockInfo> iter = propellant.listIterator(); iter.hasNext(); ) {
                int index = iter.nextIndex();
                StructureBlockInfo info = iter.next();

                Block block = info.state().getBlock();
                if (!(block instanceof BigCannonPropellantBlock cpropel) || !cpropel.isValidAddition(info, index, orientation)) {
                    return false;
                }

                BigCannonPropellantCompatibilities compatibilities = BigCannonPropellantCompatibilityHandler.getCompatibilities(block);
                boolean firstAndPreviouslyUnrestricted = false;
                if (!foundBlocks.contains(block)) {
                    foundBlocks.add(block);
                    for (Map.Entry<Block, Integer> entry : compatibilities.validPropellantCounts().entrySet()) {
                        Block block1 = entry.getKey();
                        int oldCount = allowedCounts.getOrDefault(block1, -1);
                        int newCount = entry.getValue();
                        if (newCount >= 0 && (oldCount < 0 || newCount < oldCount)) {
                            firstAndPreviouslyUnrestricted = block == block1 && !allowedCounts.containsKey(block);
                            allowedCounts.put(block1, newCount);
                        }
                    }
                }
                if (allowedCounts.containsKey(block) && !firstAndPreviouslyUnrestricted) {
                    int allowed = allowedCounts.get(block);
                    if (allowed <= 0) {
                        return false;
                    }
                    allowedCounts.put(block, allowed - 1);
                }
            }
            return true;
        }
    }
}
