package net.bethetka.livebreech.cannon;

import javax.annotation.Nullable;

public enum SableCannonKind {
    BIG_CANNON("big_cannon"),
    AUTOCANNON("autocannon"),
    MEDIUM_CANNON("medium_cannon");

    private final String serializedName;

    SableCannonKind(String serializedName) {
        this.serializedName = serializedName;
    }

    public String getSerializedName() {
        return this.serializedName;
    }

    @Nullable
    public static SableCannonKind byName(String name) {
        for (SableCannonKind kind : values()) {
            if (kind.serializedName.equals(name)) {
                return kind;
            }
        }
        return null;
    }
}
