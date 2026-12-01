package com.yan.herobrian.ai;

import com.yan.herobrian.entity.HerobrianEntity;
import com.yan.herobrian.settings.DetectionMode;
import com.yan.herobrian.settings.Settings;
import com.yan.herobrian.settings.TargetMobs;
import com.yan.herobrian.settings.TargetPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class TargetPolicy {

    public static final double HUNT_RANGE = 512.0;

    private final Set<UUID> provoked = new HashSet<>();
    private final Set<UUID> seen = new HashSet<>();

    public static boolean mobsAllowed() {
        return Settings.targetMobs() == TargetMobs.HOSTILE_MOBS;
    }

    public static double followRange() {
        return Settings.detectionMode() == DetectionMode.HUNT_PLAYER
                ? HUNT_RANGE
                : Settings.detectionRadiusBlocks();
    }

    public boolean playerAllowed(Player player) {
        return Settings.targetPlayer() == TargetPlayer.ON_SIGHT
                || provoked.contains(player.getUUID());
    }

    public boolean canTarget(LivingEntity target) {
        if (target instanceof HerobrianEntity) return false;
        if (target instanceof Player player) return playerAllowed(player);
        return target instanceof Enemy && mobsAllowed();
    }

    public void onDamaged(Entity source) {
        if (source instanceof Player player) provoked.add(player.getUUID());
    }

    public void observe(ServerLevel level, HerobrianEntity self) {
        double r = Settings.detectionRadiusBlocks();
        double r2 = r * r;
        for (ServerPlayer p : level.players()) {
            if (!eligible(p)) continue;
            if (self.distanceToSqr(p) <= r2 && self.hasLineOfSight(p)) {
                seen.add(p.getUUID());
            }
        }
    }

    public Player hunted(ServerLevel level, HerobrianEntity self) {
        if (Settings.detectionMode() != DetectionMode.HUNT_PLAYER) return null;

        ServerPlayer best = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            if (!seen.contains(p.getUUID()) || !eligible(p) || !playerAllowed(p)) continue;
            double d = self.distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    private static boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }
}