package com.yan.herobrian.settings;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public enum SpawnStructure implements Labeled {
    VILLAGE("Villages"),
    ZOMBIE_VILLAGE("Zombie Villages"),
    WOODLAND_MANSION("Woodland Mansion"),
    PILLAGER_OUTPOST("Pillager Outpost"),
    WITCH_HUT("Witch Hut");

    private final Component label;

    SpawnStructure(String name) {
        this.label = Component.literal(name);
    }

    public boolean matches(Identifier id, boolean zombie) {
        String path = id.getPath();
        return switch (this) {
            case VILLAGE -> path.startsWith("village_") && !zombie;
            case ZOMBIE_VILLAGE -> path.startsWith("village_") && zombie;
            case WOODLAND_MANSION -> path.equals("mansion");
            case PILLAGER_OUTPOST -> path.equals("pillager_outpost");
            case WITCH_HUT -> path.equals("swamp_hut");
        };
    }

    @Override
    public Component label() {
        return label;
    }
}