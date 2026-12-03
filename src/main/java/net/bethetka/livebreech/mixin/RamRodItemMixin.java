package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.loading.CrossLevelCannonLoading;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rbasamoyai.createbigcannons.equipment.manual_loading.RamRodItem;

@Mixin(RamRodItem.class)
public abstract class RamRodItemMixin {

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void lb$crossSubLevelRamRod(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Player player = context.getPlayer();
        if (player instanceof DeployerFakePlayer && !RamRodItem.deployersCanUse()) {
            return;
        }
        if (context.getLevel().isClientSide) {
            return;
        }
        InteractionResult res = CrossLevelCannonLoading.tryCrossLevelRamRod((RamRodItem) (Object) this, context);
        if (res != InteractionResult.PASS) {
            cir.setReturnValue(res);
        }
    }
}
