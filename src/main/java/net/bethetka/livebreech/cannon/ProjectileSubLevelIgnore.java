package net.bethetka.livebreech.cannon;

import java.util.UUID;
import javax.annotation.Nullable;

public interface ProjectileSubLevelIgnore {

    void lb$setIgnoredSubLevel(@Nullable UUID subLevelId, int ticks);

    @Nullable
    UUID lb$getIgnoredSubLevelId();

    int lb$getIgnoredSubLevelTicks();
}
