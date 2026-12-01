package com.yan.herobrian.settings;

import net.minecraft.network.chat.Component;

public enum TargetMobs implements Labeled {
    HOSTILE_MOBS("Hostile Mobs"),
    ONLY_PLAYER("Only Player");

    private final Component label;

    TargetMobs(String name) {
        this.label = Component.literal(name);
    }

    @Override
    public Component label() {
        return label;
    }
}