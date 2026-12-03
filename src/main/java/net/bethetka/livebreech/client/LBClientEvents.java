package net.bethetka.livebreech.client;

import net.bethetka.livebreech.LiveBreech;
import net.bethetka.livebreech.registry.LBModEntities;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = LiveBreech.MOD_ID, value = Dist.CLIENT)
public final class LBClientEvents {

    private LBClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LBModEntities.SABLE_AUTOCANNON_SEAT.get(), NoopRenderer::new);
    }
}
