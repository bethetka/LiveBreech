package net.bethetka.livebreech.registry;

import net.bethetka.livebreech.LiveBreech;
import net.bethetka.livebreech.entity.SableAutocannonSeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LBModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, LiveBreech.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<SableAutocannonSeatEntity>> SABLE_AUTOCANNON_SEAT =
            ENTITIES.register("sable_autocannon_seat", () ->
                    EntityType.Builder.<SableAutocannonSeatEntity>of(SableAutocannonSeatEntity::new, MobCategory.MISC)
                            .sized(0.25f, 0.25f)
                            .noSummon()
                            .fireImmune()
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .build("sable_autocannon_seat"));

    private LBModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
