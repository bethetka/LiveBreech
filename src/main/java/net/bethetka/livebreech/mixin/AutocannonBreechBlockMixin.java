package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.firing.SableAutocannonFiring;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AbstractAutocannonBreechBlockEntity;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AutocannonBreechBlock;
import rbasamoyai.createbigcannons.munitions.autocannon.ammo_container.AutocannonAmmoContainerItem;

@Mixin(AutocannonBreechBlock.class)
public abstract class AutocannonBreechBlockMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void lb$handleAssembledUseItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<ItemInteractionResult> cir
    ) {
        if (!state.getValue(AutocannonBreechBlock.HANDLE) || !stack.isEmpty()) {
            return;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return;
        }
        // When empty-handed and NOT sneaking on an assembled Handle Autocannon:
        // Only remove magazine if it is completely empty; otherwise defer to useWithoutItem to mount manual control!
        if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof AbstractAutocannonBreechBlockEntity breech) {
            ItemStack mag = breech.getMagazine();
            boolean hasEmptyMag = !mag.isEmpty()
                    && mag.getItem() instanceof AutocannonAmmoContainerItem
                    && AutocannonAmmoContainerItem.getTotalAmmoCount(mag) == 0;
            if (!hasEmptyMag) {
                cir.setReturnValue(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
            }
        }
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void lb$mountManualAutocannon(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!state.getValue(AutocannonBreechBlock.HANDLE) || player.isShiftKeyDown()) {
            return;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null) {
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            if (SableCannonRegistry.findBySubLevel(serverLevel, subLevel.getUniqueId()) != null
                    && SableAutocannonFiring.tryMountPlayer(serverLevel, pos, player)) {
                cir.setReturnValue(InteractionResult.CONSUME);
            }
        } else {
            // Client-side: acknowledge interaction so server mounts player instead of removing the seat
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
