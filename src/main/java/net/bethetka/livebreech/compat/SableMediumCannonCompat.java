package net.bethetka.livebreech.compat;

import net.bethetka.livebreech.cannon.SableCannonAssembly;
import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonKind;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.firing.SableCannonFiringUtil;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import rbasamoyai.createbigcannons.cannon_control.cannon_types.ICannonContraptionType;
import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;
import rbasamoyai.createbigcannons.cannons.ItemCannonBehavior;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.effects.particles.explosions.CannonBlastWaveEffectParticleData;
import rbasamoyai.createbigcannons.effects.particles.plumes.BigCannonPlumeParticleData;
import rbasamoyai.createbigcannons.effects.particles.smoke.QuickFiringBreechSmokeParticleData;
import rbasamoyai.createbigcannons.index.CBCBlocks;
import rbasamoyai.createbigcannons.index.CBCSoundEvents;
import rbasamoyai.createbigcannons.utils.CBCRegistryUtils;
import rbasamoyai.ritchiesprojectilelib.RitchiesProjectileLib;
import riftyboi.cbcmodernwarfare.cannon_control.cannon_types.CBCMWCannonContraptionTypes;
import riftyboi.cbcmodernwarfare.cannon_control.contraption.MountedMediumcannonContraption;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.IMediumcannonBlockEntity;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.MediumcannonBarrelBlock;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.MediumcannonBlock;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.breech.MediumcannonBreechBlock;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.breech.MediumcannonBreechBlockEntity;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.material.MediumcannonMaterial;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.material.MediumcannonMaterialProperties;
import riftyboi.cbcmodernwarfare.cannons.medium_cannon.recoil_barrel.MediumcannonRecoilBarrelBlockEntity;
import riftyboi.cbcmodernwarfare.index.CBCModernWarfareItem;
import riftyboi.cbcmodernwarfare.munitions.medium_cannon.AbstractMediumcannonProjectile;
import riftyboi.cbcmodernwarfare.munitions.medium_cannon.MediumcannonAmmoItem;
import riftyboi.cbcmodernwarfare.munitions.medium_cannon.config.MediumcannonProjectilePropertiesComponent;

/**
 * Optional compatibility layer for CBC Neo Warfare (Medium Cannons & Compact Cannon Mount).
 * Only loaded when cbcmodernwarfare is present at runtime.
 */
public final class SableMediumCannonCompat {

    private SableMediumCannonCompat() {
    }

    public static boolean isMediumCannonBlock(Block block) {
        return block instanceof MediumcannonBlock;
    }

    public static ICannonContraptionType getMediumCannonType() {
        return CBCMWCannonContraptionTypes.MEDIUMCANNON;
    }

    public static BlockState normalizeDisassembledState(BlockState state) {
        if (state.hasProperty(MediumcannonBarrelBlock.ASSEMBLED) && state.getValue(MediumcannonBarrelBlock.ASSEMBLED)) {
            return state.setValue(MediumcannonBarrelBlock.ASSEMBLED, false);
        }
        if (state.hasProperty(MediumcannonBreechBlock.ASSEMBLED) && state.getValue(MediumcannonBreechBlock.ASSEMBLED)) {
            return state.setValue(MediumcannonBreechBlock.ASSEMBLED, false);
        }
        return state;
    }

    public static void cleanupDisassemblyBlocks(ServerLevel level, List<BlockPos> plotBlocks) {
        for (BlockPos pos : plotBlocks) {
            if (level.getBlockEntity(pos) instanceof MediumcannonRecoilBarrelBlockEntity recoilBE) {
                recoilBE.toAnimate.clear();
            }
        }
    }

    @Nullable
    public static SableCannonAssembly.CollectedCannon collectMediumCannonBlocks(ServerLevel level, BlockPos pos) throws AssemblyException {
        BlockState startState = level.getBlockState(pos);
        if (!(startState.getBlock() instanceof MediumcannonBlock startCannon)) {
            return null;
        }
        if (!startCannon.isComplete(startState)) {
            throw AbstractMountedCannonContraption.hasIncompleteCannonBlocks(pos);
        }

        MediumcannonMaterial material = startCannon.getMediumcannonMaterial();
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
        while (nextState.getBlock() instanceof MediumcannonBlock cBlock
                && isMediumCannonConnected(level, nextState, cursor.relative(positive), positive, material)) {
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
        while (nextState.getBlock() instanceof MediumcannonBlock cBlock
                && isMediumCannonConnected(level, nextState, cursor.relative(negative), negative, material)) {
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
        if (!(breechState.getBlock() instanceof MediumcannonBreechBlock)) {
            throw MountedMediumcannonContraption.noAutocannonBreech();
        }
        Direction initialOrientation = breechState.getValue(BlockStateProperties.FACING);
        float weight = cannonBlocks.size() * material.properties().weight();

        return new SableCannonAssembly.CollectedCannon(
                SableCannonKind.MEDIUM_CANNON,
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

    private static boolean isMediumCannonConnected(LevelAccessor level, BlockState state, BlockPos pos, Direction connection, MediumcannonMaterial material) {
        MediumcannonBlock cBlock = (MediumcannonBlock) state.getBlock();
        if (cBlock.getMediumcannonMaterialInLevel(level, state, pos) != material) {
            return false;
        }
        return level.getBlockEntity(pos) instanceof IMediumcannonBlockEntity cbe
                && level.getBlockEntity(pos.relative(connection.getOpposite())) instanceof IMediumcannonBlockEntity cbe1
                && cbe.cannonBehavior().isConnectedTo(connection.getOpposite())
                && cbe1.cannonBehavior().isConnectedTo(connection);
    }

    public static void tick(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        // MediumcannonBreechBlockEntity and MediumcannonRecoilBarrelBlockEntity tick natively inside the Sable SubLevel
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

    public static void fireShot(ServerLevel level, SableCannonMount mount, SableCannonAttachment att, ServerSubLevel subLevel) {
        BlockPos breechPos = att.getPlotBreechPos();
        if (!(level.getBlockEntity(breechPos) instanceof MediumcannonBreechBlockEntity breech) || !breech.canFire()) {
            return;
        }
        if (breech.getOpenProgress() > 0) {
            return;
        }

        ItemStack foundProjectile = breech.getInputBuffer();
        if (!(foundProjectile.getItem() instanceof MediumcannonAmmoItem round)) {
            return;
        }
        if (CBCModernWarfareItem.EMPTY_MEDIUMCANNON_CARTRIDGE.is(foundProjectile.getItem())) {
            return;
        }

        MediumcannonMaterial material = att.getMaterialId() != null ? MediumcannonMaterial.fromNameOrNull(att.getMaterialId()) : null;
        if (material == null) {
            BlockState breechState = level.getBlockState(breechPos);
            if (breechState.getBlock() instanceof MediumcannonBlock mb) {
                material = mb.getMediumcannonMaterial();
            } else {
                return;
            }
        }

        Direction dir = att.getInitialOrientation();
        ItemStack spentStack = round.getSpentItem(foundProjectile);
        MediumcannonMaterialProperties properties = material.properties();
        MediumcannonProjectilePropertiesComponent roundProperties = round.getMediumcannonProperties(foundProjectile);
        boolean canFail = !CBCConfigs.server().failure.disableAllFailure.get();

        float speed = properties.baseSpeed();
        float spread = properties.baseSpread();
        boolean canSquib = (roundProperties == null || roundProperties.canSquib()) && canFail;

        BlockPos currentPos = breechPos.relative(dir);
        BlockPos lastBarrelPos = breechPos;
        int barrelTravelled = 0;
        boolean squib = false;
        List<MediumcannonRecoilBarrelBlockEntity> recoilBarrels = new ArrayList<>();

        while (level.getBlockEntity(currentPos) instanceof IMediumcannonBlockEntity mediumBE) {
            BlockState barrelState = level.getBlockState(currentPos);
            if (!(barrelState.getBlock() instanceof MediumcannonBlock)) {
                break;
            }
            if (mediumBE instanceof MediumcannonRecoilBarrelBlockEntity recoilBE) {
                recoilBarrels.add(recoilBE);
            }
            ItemCannonBehavior behavior = mediumBE.cannonBehavior();
            if (behavior.canLoadItem(foundProjectile)) {
                ++barrelTravelled;
                lastBarrelPos = currentPos;
                if (barrelTravelled <= properties.maxSpeedIncreases()) {
                    speed += properties.speedIncreasePerBarrel();
                }
                spread = Math.max(0.0f, spread - properties.spreadReductionPerBarrel());
                if (canSquib && barrelTravelled > properties.maxBarrelLength()) {
                    behavior.tryLoadingItem(foundProjectile);
                    if (mediumBE instanceof SmartBlockEntity sbe) {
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

        if (squib) {
            return;
        }

        if (!recoilBarrels.isEmpty()) {
            breech.setPower(barrelTravelled);
            breech.handleFiring();
            for (MediumcannonRecoilBarrelBlockEntity recoilBE : recoilBarrels) {
                recoilBE.handleFiring();
                recoilBE.notifyUpdate();
            }
        }

        Vec3 localDir = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        Vec3 vec = att.localDirToWorld(subLevel, localDir);
        Vec3 muzzlePlotPos = Vec3.atCenterOf(lastBarrelPos).add(localDir.scale(0.6));
        Vec3 spawnPos = att.plotToWorld(subLevel, muzzlePlotPos);

        float recoilMagnitude = properties.baseRecoil();
        boolean isTracer = CBCConfigs.server().munitions.allAutocannonProjectilesAreTracers.get() || round.isTracer(foundProjectile);

        AbstractMediumcannonProjectile projectile = round.getMediumcannonProjectile(foundProjectile, level);
        if (projectile != null) {
            projectile.setPos(spawnPos);
            projectile.setChargePower(barrelTravelled);
            projectile.setTracer(isTracer);
            projectile.shoot(vec.x, vec.y, vec.z, speed, spread);
            SableCannonFiringUtil.prepareProjectile(level, mount, subLevel, projectile);
            projectile.xRotO = projectile.getXRot();
            projectile.yRotO = projectile.getYRot();
            level.addFreshEntity(projectile);

            if (roundProperties != null) {
                recoilMagnitude += (float) roundProperties.addedRecoil();
            }
        }

        recoilMagnitude *= CBCConfigs.server().cannons.bigCannonRecoilScale.getF();
        SableCannonFiringUtil.applyParentRecoil(level, mount, vec, recoilMagnitude);

        breech.clearInputBuffer();
        breech.setInputBuffer(spentStack);
        breech.notifyUpdate();
        att.setHasFired(true);

        float soundPower = Mth.clamp(barrelTravelled / 10f, 0.25f, 1.0f);
        float tone = 2 + soundPower * -6 + level.random.nextFloat() * 3f - 1.5f;
        float pitch = (float) Mth.clamp(Math.pow(2, tone / 12f), 0.5f, 2.0f);
        double shakeDistance = barrelTravelled * CBCConfigs.server().cannons.bigCannonBlastDistanceMultiplier.getF() * 0.6;
        float volume = 10 + soundPower * 20;

        BigCannonPlumeParticleData plumeParticle = new BigCannonPlumeParticleData(Math.max(1f, barrelTravelled * 0.5f), speed, 8);
        CannonBlastWaveEffectParticleData blastEffect = new CannonBlastWaveEffectParticleData(
                shakeDistance,
                CBCRegistryUtils.getSoundEventRegistry().wrapAsHolder(CBCSoundEvents.FIRE_BIG_CANNON.getMainEvent()),
                SoundSource.BLOCKS,
                volume,
                pitch,
                2,
                speed
        );
        Packet<?> blastWavePacket = new ClientboundLevelParticlesPacket(blastEffect, true, spawnPos.x, spawnPos.y, spawnPos.z, 0, 0, 0, 1, 0);
        double blastDistSqr = volume * volume * 256 * 1.21;
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, plumeParticle, true, spawnPos.x, spawnPos.y, spawnPos.z, 0, vec.x, vec.y, vec.z, 1.0f);
            if (player.distanceToSqr(spawnPos.x, spawnPos.y, spawnPos.z) < blastDistSqr) {
                player.connection.send(blastWavePacket);
            }
        }

        if (projectile != null && CBCConfigs.server().munitions.projectilesCanChunkload.get()) {
            ChunkPos cpos = new ChunkPos(BlockPos.containing(projectile.position()));
            RitchiesProjectileLib.queueForceLoad(level, cpos.x, cpos.z);
        }
    }

    public static InteractionResult handleBreechUseWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return InteractionResult.PASS;
        }
        if (!(state.getBlock() instanceof MediumcannonBlock cBlock)
                || !(level.getBlockEntity(pos) instanceof MediumcannonBreechBlockEntity breech)) {
            return InteractionResult.PASS;
        }
        Direction side = hitResult.getDirection();
        if (cBlock.getFacing(state).getAxis() != side.getAxis() || breech.cannonBehavior().isConnectedTo(side)) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel) {
            if (!breech.onInteractionCooldown()) {
                SoundEvent sound = breech.getOpenProgress() == 0 ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
                level.playSound(null, player.blockPosition(), sound, SoundSource.BLOCKS, 1.0f, 1.5f);
            }
            breech.toggleOpening();

            if (breech.getOpenDirection() > 0 || (MediumcannonBreechBlockEntity.isInstantOpen() && breech.isOpen())) {
                ItemStack extract = breech.getInputBuffer();
                Vec3 localNormal = new Vec3(side.step());
                Vec3 worldDir = subLevel.logicalPose().transformNormal(localNormal).normalize();
                if (!extract.isEmpty()) {
                    Vec3 globalPos = subLevel.logicalPose().transformPosition(Vec3.atCenterOf(pos).add(localNormal.scale(1.1)));
                    if (CBCConfigs.server().munitions.quickFiringBreechItemGoesToInventory.get()) {
                        if (!player.addItem(extract) && !player.isCreative()) {
                            ItemEntity item = player.drop(extract, false);
                            if (item != null) {
                                item.setNoPickUpDelay();
                                item.setTarget(player.getUUID());
                            }
                        }
                    } else {
                        Vec3 vel = worldDir.scale(0.075);
                        ItemEntity item = new ItemEntity(level, globalPos.x, globalPos.y, globalPos.z, extract, vel.x, vel.y, vel.z);
                        item.setPickUpDelay(CBCConfigs.server().munitions.quickFiringBreechItemPickupDelay.get());
                        level.addFreshEntity(item);
                    }
                    breech.clearInputBuffer();
                }

                SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, subLevel.getUniqueId());
                if (mount != null && mount.lb$getSableCannon() != null && mount.lb$getSableCannon().hasFired()) {
                    Vec3 smokePos = subLevel.logicalPose().transformPosition(Vec3.atCenterOf(pos).add(localNormal.scale(0.6)));
                    Vec3 vel = worldDir.scale(0.075);
                    serverLevel.sendParticles(QuickFiringBreechSmokeParticleData.instance(), smokePos.x, smokePos.y, smokePos.z, 0, vel.x, vel.y, vel.z, 1);
                    mount.lb$getSableCannon().setHasFired(false);
                }
            }
            breech.notifyUpdate();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static ItemInteractionResult handleBreechUseItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(state.getBlock() instanceof MediumcannonBlock cBlock)
                || !(level.getBlockEntity(pos) instanceof MediumcannonBreechBlockEntity breech)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Direction side = hitResult.getDirection();
        if (cBlock.getFacing(state).getAxis() != side.getAxis() || breech.cannonBehavior().isConnectedTo(side)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!breech.isOpen() || breech.onInteractionCooldown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(stack.getItem() instanceof MediumcannonAmmoItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!level.isClientSide) {
            if (breech.isInputFull()) {
                return ItemInteractionResult.FAIL;
            }
            ItemStack copy = stack.copy();
            copy.setCount(1);
            breech.setInputBuffer(copy);
            breech.notifyUpdate();
            SoundType sound = CBCBlocks.BIG_CARTRIDGE.getDefaultState().getSoundType();
            level.playSound(null, player.blockPosition(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static ItemStack armInsert(Level level, SableCannonAttachment att, ItemStack stack, boolean simulate) {
        if (!(stack.getItem() instanceof MediumcannonAmmoItem)) {
            return stack;
        }
        BlockEntity be = level.getBlockEntity(att.getPlotBreechPos());
        if (!(be instanceof MediumcannonBreechBlockEntity breech) || !breech.canBeAutomaticallyLoaded()) {
            return stack;
        }
        ItemStack existing = breech.getInputBuffer();
        if (existing.getItem() instanceof MediumcannonAmmoItem
                && !CBCModernWarfareItem.EMPTY_MEDIUMCANNON_CARTRIDGE.is(existing.getItem())) {
            return stack;
        }
        if (simulate) {
            stack.setCount(1);
        } else {
            ItemStack single = stack.copy();
            single.setCount(1);
            breech.setInputBuffer(single);
            int cooldown = (int) (CBCConfigs.server().cannons.quickfiringBreechLoadingCooldown.get() * 1.5d);
            breech.setLoadingCooldown(cooldown);
            breech.notifyUpdate();
        }
        return existing.isEmpty() ? ItemStack.EMPTY : existing;
    }

    @Nullable
    public static IItemHandler getItemHandler(Level level, SableCannonAttachment att) {
        BlockEntity be = level.getBlockEntity(att.getPlotBreechPos());
        if (!(be instanceof MediumcannonBreechBlockEntity breech)) {
            return null;
        }
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return 1;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return breech.getInputBuffer();
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!(stack.getItem() instanceof MediumcannonAmmoItem) || breech.isInputFull()) {
                    return stack;
                }
                if (!simulate) {
                    ItemStack copy = stack.copy();
                    copy.setCount(1);
                    breech.setInputBuffer(copy);
                    breech.notifyUpdate();
                }
                ItemStack rem = stack.copy();
                rem.shrink(1);
                return rem;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                ItemStack current = breech.getInputBuffer();
                if (current.isEmpty() || amount <= 0) {
                    return ItemStack.EMPTY;
                }
                if (!simulate) {
                    breech.clearInputBuffer();
                    breech.notifyUpdate();
                }
                return current.copy();
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof MediumcannonAmmoItem;
            }
        };
    }
}
