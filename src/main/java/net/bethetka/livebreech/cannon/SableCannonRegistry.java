package net.bethetka.livebreech.cannon;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

public class SableCannonRegistry {

    private static final Map<ResourceKey<Level>, Map<UUID, SableCannonMount>> BY_LEVEL = new ConcurrentHashMap<>();

    public static void register(ServerLevel level, UUID subLevelId, SableCannonMount mount) {
        BY_LEVEL.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(subLevelId, mount);
    }

    public static void unregister(ServerLevel level, UUID subLevelId) {
        Map<UUID, SableCannonMount> map = BY_LEVEL.get(level.dimension());
        if (map != null) {
            map.remove(subLevelId);
        }
    }

    @Nullable
    public static SableCannonMount findBySubLevel(ServerLevel level, UUID subLevelId) {
        Map<UUID, SableCannonMount> map = BY_LEVEL.get(level.dimension());
        return map != null ? map.get(subLevelId) : null;
    }

    public static Collection<SableCannonMount> getActiveMounts(ServerLevel level) {
        Map<UUID, SableCannonMount> map = BY_LEVEL.get(level.dimension());
        return map != null ? map.values() : Collections.emptyList();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            Map<UUID, SableCannonMount> removed = BY_LEVEL.remove(serverLevel.dimension());
            if (removed != null) {
                for (SableCannonMount mount : removed.values()) {
                    SableCannonAttachment att = mount.lb$getSableCannon();
                    if (att != null) {
                        att.releaseConstraint();
                    }
                }
            }
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        for (Map<UUID, SableCannonMount> map : BY_LEVEL.values()) {
            for (SableCannonMount mount : map.values()) {
                SableCannonAttachment att = mount.lb$getSableCannon();
                if (att != null) {
                    att.releaseConstraint();
                }
            }
        }
        BY_LEVEL.clear();
    }
}
