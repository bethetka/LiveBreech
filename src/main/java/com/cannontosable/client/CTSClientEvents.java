package com.cannontosable.client;

import com.cannontosable.CannonToSable;
import com.cannontosable.registry.CTSModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = CannonToSable.MOD_ID, value = Dist.CLIENT)
public final class CTSClientEvents {

    private CTSClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CTSModEntities.SABLE_AUTOCANNON_SEAT.get(), NoopRenderer::new);
    }
}
