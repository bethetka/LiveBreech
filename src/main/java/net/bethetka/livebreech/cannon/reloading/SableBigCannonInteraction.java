package net.bethetka.livebreech.cannon.reloading;

import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.firing.SableBigCannonFiring;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.cannon_end.BigCannonEnd;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.effects.particles.smoke.QuickFiringBreechSmokeParticleData;
import rbasamoyai.createbigcannons.equipment.manual_loading.HandloadingTool;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonMunitionBlock;

/**
 * Enables live reloading of assembled Big Cannons on Sable SubLevels without disassembling:
 * - Direct handloading of munitions into any open barrel / open breech end
 * - Drop Mortar round dropping on assembled mortar SubLevels
 * - Full Quick-Firing Breech interaction (open/close lever, casing ejection, breech smoke, munition loading, ramrod/worm)
 * - RamRodItem and WormItem work natively via UseOnContext on real SubLevel blocks
 */
public final class SableBigCannonInteraction {

    private SableBigCannonInteraction() {
    }

    public static ItemInteractionResult handleBigCannonUseItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(state.getBlock() instanceof BigCannonBlock cBlock) || !(level.getBlockEntity(pos) instanceof IBigCannonBlockEntity cbe)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        Direction side = hitResult.getDirection();
        if (cBlock.getFacing(state).getAxis() != side.getAxis() || cbe.cannonBehavior().isConnectedTo(side)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Only allow handloading into open barrel ends (muzzle or open sliding/screw breech)
        if (cBlock.getOpeningType(level, state, pos) != BigCannonEnd.OPEN) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (Block.byItem(stack.getItem()) instanceof BigCannonMunitionBlock munition) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                StructureBlockInfo loadInfo = munition.getHandloadingInfo(stack, pos, side, level.registryAccess());
                boolean loaded = false;

                SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, subLevel.getUniqueId());
                if (mount != null && mount.lb$getSableCannon() != null && subLevel instanceof ServerSubLevel serverSub) {
                    SableCannonAttachment att = mount.lb$getSableCannon();
                    if (SableBigCannonFiring.isDropMortar(serverLevel, att)) {
                        if (!player.getCooldowns().isOnCooldown(stack.getItem())
                                && SableBigCannonFiring.tryDroppingMortarRound(serverLevel, mount, att, serverSub, stack)) {
                            player.getCooldowns().addCooldown(stack.getItem(), CBCConfigs.server().cannons.dropMortarItemCooldown.get());
                            loaded = true;
                        }
                    } else if (cbe.cannonBehavior().tryLoadingBlock(loadInfo)) {
                        cbe.cannonBehavior().blockEntity.notifyUpdate();
                        loaded = true;
                    }
                } else if (cbe.cannonBehavior().tryLoadingBlock(loadInfo)) {
                    cbe.cannonBehavior().blockEntity.notifyUpdate();
                    loaded = true;
                }

                if (loaded) {
                    SoundType sound = loadInfo.state().getSoundType();
                    level.playSound(null, player.blockPosition(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    public static InteractionResult handleQuickfiringUseWithoutItem(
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
        if (!(state.getBlock() instanceof BigCannonBlock cBlock)
                || !(level.getBlockEntity(pos) instanceof QuickfiringBreechBlockEntity breech)) {
            return InteractionResult.PASS;
        }
        Direction side = hitResult.getDirection();
        if (!isValidQuickfiringSide(state, cBlock, breech, side)) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel) {
            Direction pushDirection = cBlock.getFacing(state);
            BlockPos nextPos = pos.relative(pushDirection);

            if (!breech.onInteractionCooldown()) {
                SoundEvent sound = breech.getOpenProgress() == 0 ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
                level.playSound(null, player.blockPosition(), sound, SoundSource.BLOCKS, 1.0f, 1.5f);
            }
            breech.toggleOpening();
            breech.notifyUpdate();

            if (breech.getOpenDirection() > 0 || (QuickfiringBreechBlockEntity.isInstantOpen() && breech.isOpen())) {
                BlockEntity be1 = level.getBlockEntity(nextPos);
                if (be1 instanceof IBigCannonBlockEntity cbe1) {
                    StructureBlockInfo info1 = cbe1.cannonBehavior().block();
                    ItemStack extract = info1.state().getBlock() instanceof BigCannonMunitionBlock munition
                            ? munition.getExtractedItem(info1, level.registryAccess())
                            : ItemStack.EMPTY;
                    Vec3 localNormal = new Vec3(pushDirection.getOpposite().step());
                    Vec3 worldDir = subLevel.logicalPose().transformNormal(localNormal).normalize();

                    if (!extract.isEmpty()) {
                        Vec3 ejectLocal = Vec3.atCenterOf(pos).add(localNormal.scale(1.1));
                        Vec3 globalPos = subLevel.logicalPose().transformPosition(ejectLocal);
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
                    }
                    cbe1.cannonBehavior().removeBlock();
                    cbe1.cannonBehavior().blockEntity.notifyUpdate();

                    SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, subLevel.getUniqueId());
                    if (mount != null && mount.lb$getSableCannon() != null && mount.lb$getSableCannon().hasFired()) {
                        Vec3 smokeLocal = Vec3.atCenterOf(pos).add(localNormal.scale(0.6));
                        Vec3 globalPos = subLevel.logicalPose().transformPosition(smokeLocal);
                        Vec3 vel = worldDir.scale(0.075);
                        serverLevel.sendParticles(QuickFiringBreechSmokeParticleData.instance(), globalPos.x, globalPos.y, globalPos.z, 0, vel.x, vel.y, vel.z, 1);
                        mount.lb$getSableCannon().setHasFired(false);
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static ItemInteractionResult handleQuickfiringUseItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(state.getBlock() instanceof BigCannonBlock cBlock)
                || !(level.getBlockEntity(pos) instanceof QuickfiringBreechBlockEntity breech)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        Direction side = hitResult.getDirection();
        if (!isValidQuickfiringSide(state, cBlock, breech, side)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!breech.isOpen() || breech.onInteractionCooldown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        Direction breechFacing = cBlock.getFacing(state);
        Direction pushDirection = breechFacing;
        BlockPos nextPos = pos.relative(pushDirection);

        if (Block.byItem(stack.getItem()) instanceof BigCannonMunitionBlock munition && breechFacing.getAxis() == side.getAxis()) {
            BlockEntity be1 = level.getBlockEntity(nextPos);
            if (!(be1 instanceof IBigCannonBlockEntity cbe1)) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            StructureBlockInfo loadInfo = munition.getHandloadingInfo(stack, nextPos, pushDirection, level.registryAccess());
            StructureBlockInfo info1 = cbe1.cannonBehavior().block();

            if (!level.isClientSide) {
                if (!info1.state().isAir()) {
                    BlockPos posAfter = nextPos.relative(pushDirection);
                    BlockEntity be2 = level.getBlockEntity(posAfter);
                    if (!(be2 instanceof IBigCannonBlockEntity cbe2) || !cbe2.cannonBehavior().canLoadBlock(info1)) {
                        return ItemInteractionResult.FAIL;
                    }
                    cbe2.cannonBehavior().loadBlock(info1);
                    cbe2.cannonBehavior().blockEntity.notifyUpdate();
                    cbe1.cannonBehavior().removeBlock();
                }
                if (cbe1.cannonBehavior().tryLoadingBlock(loadInfo)) {
                    cbe1.cannonBehavior().blockEntity.notifyUpdate();
                    SoundType sound = loadInfo.state().getSoundType();
                    level.playSound(null, player.blockPosition(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.getItem() instanceof HandloadingTool && !player.getCooldowns().isOnCooldown(stack.getItem())) {
            // Forward ramrod/worm directly to the chamber block (nextPos) in the SubLevel!
            BlockHitResult chamberHit = new BlockHitResult(Vec3.atCenterOf(nextPos), side, nextPos, false);
            UseOnContext chamberCtx = new UseOnContext(player, hand, chamberHit);
            InteractionResult res = stack.getItem().useOn(chamberCtx);
            return res.consumesAction() ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static boolean isValidQuickfiringSide(BlockState state, BigCannonBlock cBlock, QuickfiringBreechBlockEntity breech, Direction side) {
        if (breech.cannonBehavior().isConnectedTo(side)) {
            return false;
        }
        Direction breechFacing = cBlock.getFacing(state);
        if (breechFacing.getAxis() != side.getAxis()) {
            if (breechFacing.getAxis().isHorizontal()) {
                return breechFacing.getCounterClockWise() == side;
            } else {
                Direction.Axis leverAxis = state.getValue(QuickfiringBreechBlock.AXIS) ? Direction.Axis.X : Direction.Axis.Z;
                boolean flag = (leverAxis == Direction.Axis.X) == (breechFacing.getAxisDirection() == Direction.AxisDirection.POSITIVE);
                Direction.AxisDirection leverDir = flag ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE;
                Direction leverSide = Direction.fromAxisAndDirection(leverAxis, leverDir);
                return leverSide == side;
            }
        }
        return true;
    }
}
