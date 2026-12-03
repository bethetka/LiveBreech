package net.bethetka.livebreech.cannon.reloading;

import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableMediumCannonBridge;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AbstractAutocannonBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlockEntity;
import rbasamoyai.createbigcannons.config.CBCConfigs;
import rbasamoyai.createbigcannons.munitions.autocannon.ammo_container.AutocannonAmmoContainerItem;
import rbasamoyai.createbigcannons.munitions.big_cannon.BigCannonMunitionBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.ProjectileBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCartridgeBlock;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.BigCartridgeBlockItem;

/**
 * Mechanical Arm loading support for cannons mounted as Sable SubLevels.
 */
public final class SableCannonArmLoading {

    private SableCannonArmLoading() {
    }

    public static ItemStack insert(Level level, SableCannonMount mount, ItemStack stack, boolean simulate) {
        SableCannonAttachment att = mount.lb$getSableCannon();
        if (att == null) {
            return stack;
        }
        SubLevel subLevel = att.resolveSubLevel(level);
        if (subLevel == null) {
            return stack;
        }
        return switch (att.getKind()) {
            case BIG_CANNON -> insertBigCannon(level, att, stack, simulate);
            case AUTOCANNON -> insertAutocannon(level, att, stack, simulate);
            case MEDIUM_CANNON -> SableMediumCannonBridge.armInsertMediumCannon(level, att, stack, simulate);
        };
    }

    private static ItemStack insertBigCannon(Level level, SableCannonAttachment att, ItemStack stack, boolean simulate) {
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof BigCannonMunitionBlock munition)) {
            return stack;
        }

        Direction pushDirection = att.getInitialOrientation();
        BlockPos startPos = att.getPlotStartPos();
        BlockPos breechPos = att.getPlotBreechPos();

        if (!(level.getBlockEntity(breechPos) instanceof QuickfiringBreechBlockEntity breech) || !breech.canBeAutomaticallyLoaded()) {
            return stack;
        }

        BlockPos nextPos = startPos.relative(pushDirection);
        int barrelLength = 0;
        while (level.getBlockEntity(nextPos) instanceof IBigCannonBlockEntity cbe2) {
            StructureBlockInfo info = cbe2.cannonBehavior().block();
            if (!info.state().isAir()) {
                return stack;
            }
            ++barrelLength;
            if (!cbe2.cannonBehavior().isConnectedTo(pushDirection)) {
                break;
            }
            nextPos = nextPos.relative(pushDirection);
        }

        BlockEntity be1 = level.getBlockEntity(startPos);
        if (!(be1 instanceof IBigCannonBlockEntity cbe1)) {
            return stack;
        }
        StructureBlockInfo firstInfo = cbe1.cannonBehavior().block();

        if (munition instanceof ProjectileBlock) {
            if (barrelLength == 0) {
                return stack;
            }
            if (firstInfo.state().getBlock() instanceof BigCartridgeBlock cartridge) {
                if (BigCartridgeBlock.getPowerFromData(firstInfo) == 0) {
                    if (!simulate) {
                        cbe1.cannonBehavior().removeBlock();
                        cbe1.cannonBehavior().tryLoadingBlock(munition.getHandloadingInfo(stack, startPos, pushDirection, level.registryAccess()));
                        cbe1.cannonBehavior().blockEntity.notifyUpdate();
                        breech.setLoadingCooldown(CBCConfigs.server().cannons.quickfiringBreechLoadingCooldown.get());
                        breech.notifyUpdate();
                    }
                    if (simulate) {
                        stack.setCount(1);
                    }
                    return cartridge.getExtractedItem(firstInfo, level.registryAccess());
                } else {
                    return stack;
                }
            }
            if (!firstInfo.state().isAir()) {
                return stack;
            }
            if (!simulate) {
                cbe1.cannonBehavior().removeBlock();
                cbe1.cannonBehavior().tryLoadingBlock(munition.getHandloadingInfo(stack, startPos, pushDirection, level.registryAccess()));
                cbe1.cannonBehavior().blockEntity.notifyUpdate();
                breech.setLoadingCooldown(CBCConfigs.server().cannons.quickfiringBreechLoadingCooldown.get());
                breech.notifyUpdate();
            }
            ItemStack copy = stack.copy();
            copy.shrink(1);
            return copy;
        }

        if (munition instanceof BigCartridgeBlock) {
            if (BigCartridgeBlockItem.getPower(stack) == 0 || !(firstInfo.state().getBlock() instanceof ProjectileBlock)) {
                return stack;
            }
            if (!simulate) {
                StructureBlockInfo oldInfo = cbe1.cannonBehavior().block();
                if (!oldInfo.state().isAir()) {
                    BlockPos posAfter = startPos.relative(pushDirection);
                    if (level.getBlockEntity(posAfter) instanceof IBigCannonBlockEntity cbeAfter) {
                        cbeAfter.cannonBehavior().loadBlock(oldInfo);
                        cbeAfter.cannonBehavior().blockEntity.notifyUpdate();
                        cbe1.cannonBehavior().removeBlock();
                    }
                }
                cbe1.cannonBehavior().tryLoadingBlock(munition.getHandloadingInfo(stack, startPos, pushDirection, level.registryAccess()));
                cbe1.cannonBehavior().blockEntity.notifyUpdate();
                breech.setLoadingCooldown(CBCConfigs.server().cannons.quickfiringBreechLoadingCooldown.get());
                breech.notifyUpdate();
            }
            ItemStack copy = stack.copy();
            copy.shrink(1);
            return copy;
        }

        return stack;
    }

    private static ItemStack insertAutocannon(Level level, SableCannonAttachment att, ItemStack stack, boolean simulate) {
        if (!(stack.getItem() instanceof AutocannonAmmoContainerItem)) {
            return stack;
        }
        BlockEntity be = level.getBlockEntity(att.getPlotBreechPos());
        if (!(be instanceof AbstractAutocannonBreechBlockEntity breech)) {
            return stack;
        }
        ItemStack oldContainer = breech.getMagazine();
        if (oldContainer.getItem() instanceof AutocannonAmmoContainerItem
                && AutocannonAmmoContainerItem.getTotalAmmoCount(oldContainer) > 0) {
            return stack;
        }
        if (simulate) {
            return ItemStack.EMPTY;
        }
        breech.setMagazine(stack);
        breech.notifyUpdate();
        return oldContainer.isEmpty() ? ItemStack.EMPTY : oldContainer.copy();
    }
}
