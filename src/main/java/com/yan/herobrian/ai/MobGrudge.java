package com.yan.herobrian.ai;

import com.yan.herobrian.entity.HerobrianEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

public final class MobGrudge {

    public static final int INTERVAL = 20;
    public static final double RANGE = 32.0;

    private MobGrudge() {}

    public static void provoke(ServerLevel level, HerobrianEntity herobrian) {
        if (herobrian.tickCount % INTERVAL != 0) return;
        if (!TargetPolicy.mobsAllowed()) return;

        for (Mob mob : level.getEntitiesOfClass(
                Mob.class,
                herobrian.getBoundingBox().inflate(RANGE),
                m -> m != herobrian
                        && m instanceof Enemy
                        && m.isAlive()
                        && ChaseController.onSurface(level, m)
                        && m.getTarget() == null)) {
            mob.setTarget(herobrian);
        }
    }
}