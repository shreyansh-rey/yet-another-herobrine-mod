package com.yan.herobrian;

import com.yan.herobrian.devtools.Debug;
import com.yan.herobrian.devtools.HBCommands;
import com.yan.herobrian.ai.LootBurner;
import com.yan.herobrian.registry.ModEntities;
import com.yan.herobrian.spawn.HerobrianSpawner;
import net.fabricmc.api.ModInitializer;

public class HerobrianMod implements ModInitializer {

    public static final String MOD_ID = "herobrian";

    @Override
    public void onInitialize() {
        Debug.Init();

        ModEntities.register();
        HerobrianSpawner.register();
        HBCommands.register();
        LootBurner.register();

        Debug.Log("You were supposed to be a Hero Brian: initialized");
    }
}