package com.cannontosable.registry;

import com.cannontosable.CannonToSable;
import com.cannontosable.entity.SableAutocannonSeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CTSModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, CannonToSable.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<SableAutocannonSeatEntity>> SABLE_AUTOCANNON_SEAT =
            ENTITIES.register("sable_autocannon_seat", () ->
                    EntityType.Builder.<SableAutocannonSeatEntity>of(SableAutocannonSeatEntity::new, MobCategory.MISC)
                            .sized(0.25f, 0.25f)
                            .noSummon()
                            .fireImmune()
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .build("sable_autocannon_seat"));

    private CTSModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
