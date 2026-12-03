package net.bethetka.livebreech;

import net.bethetka.livebreech.cannon.SableCannonPhysicsController;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.registry.LBModEntities;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(LiveBreech.MOD_ID)
public class LiveBreech {
    public static final String MOD_ID = "livebreech";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final String CBC_NEO_WARFARE_MOD_ID = "cbcmodernwarfare";

    public LiveBreech(IEventBus modBus) {
        LBModEntities.register(modBus);
        IEventBus forgeBus = NeoForge.EVENT_BUS;
        forgeBus.addListener(SableCannonPhysicsController::onPrePhysicsTick);
        forgeBus.addListener(SableCannonPhysicsController::onPostPhysicsTick);
        forgeBus.addListener(SableCannonRegistry::onLevelUnload);
        forgeBus.addListener(SableCannonRegistry::onServerStopping);
        LOGGER.info("livebreech initialized (CBC Neo Warfare present: {})", isCbcNeoWarfareLoaded());
    }

    public static boolean isCbcNeoWarfareLoaded() {
        return ModList.get().isLoaded(CBC_NEO_WARFARE_MOD_ID);
    }
}
