package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.reloading.SableBigCannonInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBaseBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.quickfiring_breech.QuickfiringBreechBlock;
import rbasamoyai.createbigcannons.cannons.big_cannons.material.BigCannonMaterial;

@Mixin(QuickfiringBreechBlock.class)
public abstract class QuickfiringBreechBlockMixin extends BigCannonBaseBlock {

    protected QuickfiringBreechBlockMixin(Properties properties, BigCannonMaterial material) {
        super(properties, material);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        InteractionResult res = SableBigCannonInteraction.handleQuickfiringUseWithoutItem(state, level, pos, player, hitResult);
        if (res != InteractionResult.PASS) {
            return res;
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        ItemInteractionResult res = SableBigCannonInteraction.handleQuickfiringUseItemOn(stack, state, level, pos, player, hand, hitResult);
        if (res != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return res;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
