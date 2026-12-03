package com.cannontosable;

import com.cannontosable.cannon.SableCannonPhysicsController;
import com.cannontosable.cannon.SableCannonRegistry;
import com.cannontosable.registry.CTSModEntities;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(CannonToSable.MOD_ID)
public class CannonToSable {
    public static final String MOD_ID = "cannontosable";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final String CBC_NEO_WARFARE_MOD_ID = "cbcmodernwarfare";

    public CannonToSable(IEventBus modBus) {
        CTSModEntities.register(modBus);
        IEventBus forgeBus = NeoForge.EVENT_BUS;
        forgeBus.addListener(SableCannonPhysicsController::onPrePhysicsTick);
        forgeBus.addListener(SableCannonPhysicsController::onPostPhysicsTick);
        forgeBus.addListener(SableCannonRegistry::onLevelUnload);
        forgeBus.addListener(SableCannonRegistry::onServerStopping);
        LOGGER.info("Cannon To Sable initialized (CBC Neo Warfare present: {})", isCbcNeoWarfareLoaded());
    }

    public static boolean isCbcNeoWarfareLoaded() {
        return ModList.get().isLoaded(CBC_NEO_WARFARE_MOD_ID);
    }
}
