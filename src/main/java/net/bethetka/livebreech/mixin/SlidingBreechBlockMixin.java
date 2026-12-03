package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.reloading.SableBigCannonInteraction;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import rbasamoyai.createbigcannons.cannons.big_cannons.breeches.sliding_breech.SlidingBreechBlock;

@Mixin(SlidingBreechBlock.class)
public abstract class SlidingBreechBlockMixin extends DirectionalAxisKineticBlock {

    protected SlidingBreechBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        ItemInteractionResult res = SableBigCannonInteraction.handleBigCannonUseItemOn(stack, state, level, pos, player, hand, hitResult);
        if (res != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return res;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }
}
