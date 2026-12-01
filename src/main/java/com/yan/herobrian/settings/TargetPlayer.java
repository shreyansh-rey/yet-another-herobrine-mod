package com.yan.herobrian.settings;

import net.minecraft.network.chat.Component;

public enum TargetPlayer implements Labeled {
    ON_SIGHT("On Sight"),
    ONCE_PROVOKED("Once Provoked");

    private final Component label;

    TargetPlayer(String name) {
        this.label = Component.literal(name);
    }

    @Override
    public Component label() {
        return label;
    }
}