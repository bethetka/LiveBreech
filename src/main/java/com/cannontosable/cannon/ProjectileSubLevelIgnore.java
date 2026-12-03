package com.cannontosable.cannon;

import java.util.UUID;
import javax.annotation.Nullable;

public interface ProjectileSubLevelIgnore {

    void cts$setIgnoredSubLevel(@Nullable UUID subLevelId, int ticks);

    @Nullable
    UUID cts$getIgnoredSubLevelId();

    int cts$getIgnoredSubLevelTicks();
}
