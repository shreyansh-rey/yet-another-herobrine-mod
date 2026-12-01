package com.yan.herobrian.settings;

import net.minecraft.network.chat.Component;

public enum DetectionMode implements Labeled {
    DETECTION_RADIUS("Detection Radius"),
    HUNT_PLAYER("Hunt Player");

    private final Component label;

    DetectionMode(String name) {
        this.label = Component.literal(name);
    }

    @Override
    public Component label() {
        return label;
    }
}