package com.yan.herobrian.settings;

import net.minecraft.network.chat.Component;

public enum Difficulty implements Labeled {
    EASY("Easy", false, false, false, false, false),
    STANDARD("Standard", true, true, true, false, false),
    HEROBRINE("Herobrine", true, true, true, true, true);

    private final Component label;
    private final boolean mace;
    private final boolean elytra;
    private final boolean netherite;
    private final boolean lob;
    private final boolean lava;

    Difficulty(String name, boolean mace, boolean elytra, boolean netherite, boolean lob, boolean lava) {
        this.label = Component.literal(name);
        this.mace = mace;
        this.elytra = elytra;
        this.netherite = netherite;
        this.lob = lob;
        this.lava = lava;
    }

    public boolean maceAllowed() {
        return mace;
    }

    public boolean elytraAllowed() {
        return elytra;
    }

    public boolean netheriteGear() {
        return netherite;
    }

    public boolean lobAllowed() {
        return lob;
    }

    public boolean lavaAllowed() {
        return lava;
    }

    @Override
    public Component label() {
        return label;
    }
}