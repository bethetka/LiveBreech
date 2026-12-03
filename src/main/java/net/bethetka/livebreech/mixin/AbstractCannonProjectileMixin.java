package net.bethetka.livebreech.mixin;

import net.bethetka.livebreech.cannon.ProjectileSubLevelIgnore;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;

@Mixin(AbstractCannonProjectile.class)
public abstract class AbstractCannonProjectileMixin extends Projectile implements ProjectileSubLevelIgnore {

    @Unique
    @Nullable
    private UUID lb$ignoredSubLevelId;

    @Unique
    private int lb$ignoredSubLevelTicks;

    protected AbstractCannonProjectileMixin(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void lb$setIgnoredSubLevel(@Nullable UUID subLevelId, int ticks) {
        this.lb$ignoredSubLevelId = subLevelId;
        this.lb$ignoredSubLevelTicks = ticks;
    }

    @Override
    @Nullable
    public UUID lb$getIgnoredSubLevelId() {
        return this.lb$ignoredSubLevelId;
    }

    @Override
    public int lb$getIgnoredSubLevelTicks() {
        return this.lb$ignoredSubLevelTicks;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void lb$tickIgnoreTimer(CallbackInfo ci) {
        if (this.lb$ignoredSubLevelTicks > 0) {
            this.lb$ignoredSubLevelTicks--;
            if (this.lb$ignoredSubLevelTicks <= 0) {
                this.lb$ignoredSubLevelId = null;
            }
        }
    }

    @ModifyArg(
            method = "clipAndDamage",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"
            ),
            index = 0
    )
    private ClipContext lb$ignoreOwnCannonSubLevel(ClipContext ctx) {
        if (this.lb$ignoredSubLevelId != null && this.lb$ignoredSubLevelTicks > 0) {
            SubLevelContainer container = SubLevelContainer.getContainer(this.level());
            if (container != null) {
                SubLevel ignored = container.getSubLevel(this.lb$ignoredSubLevelId);
                if (ignored != null && ctx instanceof ClipContextExtension ext) {
                    ext.sable$setIgnoredSubLevel(ignored);
                }
            }
        }
        return ctx;
    }
}
