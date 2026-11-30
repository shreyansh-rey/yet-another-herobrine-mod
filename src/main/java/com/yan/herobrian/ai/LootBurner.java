package com.yan.herobrian.ai;

import com.yan.herobrian.entity.HerobrianEntity;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public final class LootBurner {

    private LootBurner() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register(LootBurner::onDeath);
    }

    private static void onDeath(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof ServerPlayer)) return;
        if (!(source.getEntity() instanceof HerobrianEntity herobrian)) return;
        if (!(herobrian.level() instanceof ServerLevel level)) return;
        herobrian.onKilledPlayer(level, victim);
    }
}