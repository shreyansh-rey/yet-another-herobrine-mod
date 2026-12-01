package com.yan.herobrian.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class ChaseController {

    public enum Mode { IDLE, CHASE, KITE, FLANK, SEARCH }

    public static final double CHASE_SPEED = 1.3;
    public static final double FLANK_SPEED = 1.35;
    public static final double KITE_SPEED = 1.1;
    public static final double LEAD_TICKS = 2.0;
    public static final double CIRCLE_RANGE = 4.0;
    public static final double CIRCLE_OFFSET = 2.0;
    public static final double BACK_DIST = 2.5;
    public static final double KITE_DIST = 7.5;
    public static final double KITE_SIDE = 3.0;
    public static final int REPATH_TICKS = 8;
    public static final double REPATH_MOVE = 1.5;
    public static final double LOOK_REPATH_DOT = 0.9;
    public static final int STUCK_TICKS = 20;
    public static final double STUCK_MOVE = 0.25;
    public static final int MAX_UNSTUCK_TRIES = 3;
    public static final double DETOUR_RANGE = 4.0;

    public static final double SEARCH_SPEED = 1.15;
    public static final double SEARCH_STEP = 28.0;
    public static final double SEARCH_HUNT_RANGE = 80.0;
    public static final int SEARCH_REPATH_TICKS = 40;
    public static final double SEARCH_TURN = 0.6;
    public static final float SEARCH_NEW_HEADING = 0.2F;

    public static final int VILLAGE_SCAN_TICKS = 400;
    public static final int VILLAGE_SCAN_CHUNKS = 6;
    public static final double PATROL_RADIUS = 24.0;
    public static final double PATROL_STEP = 0.7;

    public static final int SURFACE_DEPTH = 3;
    public static final int MAX_CLIMB = 8;

    private final Mob self;
    private Mode mode = Mode.IDLE;

    private int repathTimer;
    private Vec3 lastTargetPos;
    private Vec3 lastTargetLook;

    private int strafeDir = 1;
    private int strafeTimer;

    private Vec3 stuckAnchor;
    private int stuckTimer;
    private int unstuckTries;

    private Vec3 searchHeading;
    private int searchTimer;

    private BlockPos village;
    private int villageScanTimer;
    private double patrolAngle;

    public ChaseController(Mob self) {
        this.self = self;
        self.getNavigation().setCanFloat(true);
    }

    public void setMode(Mode next) {
        if (next == mode) return;
        mode = next;
        repathTimer = 0;
        searchTimer = 0;
        if (next == Mode.IDLE) self.getNavigation().stop();
    }

    public void tick(LivingEntity target) {
        if (mode == Mode.IDLE || target == null || !target.isAlive()) return;

        updateStrafe();
        trackStuck(target);

        if (--repathTimer <= 0 || targetMoved(target)) {
            repath(target);
            repathTimer = REPATH_TICKS;
        }

        jumpIfNeeded();
    }

    public void teleportTo(double x, double y, double z) {
        self.getNavigation().stop();
        self.teleportTo(x, y, z);
        repathTimer = 0;
        stuckAnchor = null;
        stuckTimer = 0;
        unstuckTries = 0;
    }

    public void tickSearch(ServerLevel level) {
        if (mode != Mode.SEARCH) return;

        trackStuck(null);
        jumpIfNeeded();

        if (--villageScanTimer <= 0) {
            villageScanTimer = VILLAGE_SCAN_TICKS;
            BlockPos found = level.findNearestMapStructure(
                    StructureTags.VILLAGE, self.blockPosition(), VILLAGE_SCAN_CHUNKS, false);
            if (found != null) {
                if (village == null || village.distSqr(found) > 64 * 64) {
                    patrolAngle = self.getRandom().nextDouble() * Math.PI * 2.0;
                }
                village = found;
            }
        }

        if (--searchTimer > 0 && !self.getNavigation().isDone()) return;
        searchTimer = SEARCH_REPATH_TICKS;

        Mob prey = nearestHostile(level);
        Vec3 goal;
        if (prey != null) {
            Vec3 d = prey.position().subtract(self.position()).multiply(1, 0, 1);
            double len = d.length();
            goal = len <= SEARCH_STEP
                    ? prey.position()
                    : self.position().add(d.scale(SEARCH_STEP / len));
        } else if (village != null) {
            patrolAngle += PATROL_STEP;
            goal = new Vec3(
                    village.getX() + Math.cos(patrolAngle) * PATROL_RADIUS,
                    village.getY(),
                    village.getZ() + Math.sin(patrolAngle) * PATROL_RADIUS);
        } else {
            var r = self.getRandom();
            if (searchHeading == null || r.nextFloat() < SEARCH_NEW_HEADING) {
                double a = r.nextDouble() * Math.PI * 2.0;
                searchHeading = new Vec3(Math.cos(a), 0, Math.sin(a));
            } else {
                double t = r.nextGaussian() * SEARCH_TURN;
                double c = Math.cos(t), s = Math.sin(t);
                searchHeading = new Vec3(
                        searchHeading.x * c - searchHeading.z * s, 0,
                        searchHeading.x * s + searchHeading.z * c);
            }
            goal = self.position().add(searchHeading.scale(SEARCH_STEP));
        }

        if (prey == null || prey.position().distanceTo(goal) > 1.0E-3) {
            BlockPos ground = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(goal));
            if (ground.getY() - self.getBlockY() > MAX_CLIMB) {
                searchHeading = null;
                if (village != null) patrolAngle += PATROL_STEP;
                searchTimer = 0;
                return;
            }
            goal = new Vec3(goal.x, ground.getY(), goal.z);
        }

        if (!self.getNavigation().moveTo(goal.x, goal.y, goal.z, SEARCH_SPEED)) {
            searchHeading = null;
            if (village != null) patrolAngle += PATROL_STEP;
        }
    }

    public void goTo(Vec3 p, double speed) {
        trackStuck(null);
        if (--repathTimer <= 0) {
            self.getNavigation().moveTo(p.x, p.y, p.z, speed);
            repathTimer = REPATH_TICKS;
        }
        jumpIfNeeded();
    }

    public static boolean onSurface(ServerLevel level, Entity e) {
        BlockPos p = e.blockPosition();
        int top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p).getY();
        return top - p.getY() <= SURFACE_DEPTH;
    }

    private Mob nearestHostile(ServerLevel level) {
        List<Mob> found = level.getEntitiesOfClass(
                Mob.class,
                self.getBoundingBox().inflate(SEARCH_HUNT_RANGE),
                m -> m != self && m instanceof Enemy && m.isAlive() && onSurface(level, m));
        Mob best = null;
        double bestD = Double.MAX_VALUE;
        for (Mob m : found) {
            double d = self.distanceToSqr(m);
            if (d < bestD) {
                bestD = d;
                best = m;
            }
        }
        return best;
    }

    private void repath(LivingEntity target) {
        Vec3 goal = switch (mode) {
            case KITE -> kiteGoal(target);
            case FLANK -> backGoal(target);
            default -> chaseGoal(target);
        };
        double speed = switch (mode) {
            case KITE -> KITE_SPEED;
            case FLANK -> FLANK_SPEED;
            default -> CHASE_SPEED;
        };

        boolean ok = self.getNavigation().moveTo(goal.x, goal.y, goal.z, speed);
        if (!ok) {
            self.getNavigation().moveTo(target, speed);
        }
    }

    private Vec3 chaseGoal(LivingEntity target) {
        Vec3 p = target.position().add(target.getDeltaMovement().scale(LEAD_TICKS));
        if (self.distanceTo(target) < CIRCLE_RANGE) {
            Vec3 side = perpendicular(flatAway(target)).scale(strafeDir * CIRCLE_OFFSET);
            return p.add(side);
        }
        return p;
    }

    private Vec3 backGoal(LivingEntity target) {
        Vec3 look = target.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 back = flat.lengthSqr() < 1.0E-6
                ? flatAway(target)
                : flat.normalize().scale(-1);
        Vec3 p = target.position().add(target.getDeltaMovement().scale(LEAD_TICKS));
        return p.add(back.scale(BACK_DIST));
    }

    private Vec3 kiteGoal(LivingEntity target) {
        Vec3 away = flatAway(target);
        Vec3 side = perpendicular(away).scale(strafeDir * KITE_SIDE);
        return target.position().add(away.scale(KITE_DIST)).add(side);
    }

    private Vec3 flatAway(LivingEntity target) {
        Vec3 v = self.position().subtract(target.position()).multiply(1, 0, 1);
        if (v.lengthSqr() < 1.0E-6) return new Vec3(1, 0, 0);
        return v.normalize();
    }

    private Vec3 perpendicular(Vec3 v) {
        return new Vec3(-v.z, 0, v.x);
    }

    private boolean targetMoved(LivingEntity target) {
        Vec3 now = target.position();
        Vec3 look = target.getLookAngle();

        boolean moved = lastTargetPos == null
                || lastTargetPos.distanceToSqr(now) > REPATH_MOVE * REPATH_MOVE;
        boolean turned = lastTargetLook == null
                || lastTargetLook.dot(look) < LOOK_REPATH_DOT;

        if (moved || turned) {
            lastTargetPos = now;
            lastTargetLook = look;
            return true;
        }
        return false;
    }

    private void jumpIfNeeded() {
        if (!self.onGround()) return;

        if (self.horizontalCollision) {
            self.getJumpControl().jump();
            return;
        }

        Path path = self.getNavigation().getPath();
        if (path == null || path.isDone()) return;

        BlockPos next = path.getNextNodePos();
        if (next.getY() > self.getBlockY()) {
            self.getJumpControl().jump();
        }
    }

    private void trackStuck(LivingEntity target) {
        if (stuckAnchor == null) {
            stuckAnchor = self.position();
            return;
        }
        if (++stuckTimer < STUCK_TICKS) return;
        stuckTimer = 0;

        Vec3 now = self.position();
        boolean wantsMove = !self.getNavigation().isDone();
        if (wantsMove && now.distanceTo(stuckAnchor) < STUCK_MOVE) {
            unstuck();
        } else {
            unstuckTries = 0;
        }
        stuckAnchor = now;
    }

    private void unstuck() {
        if (mode == Mode.SEARCH) {
            searchHeading = null;
            searchTimer = 0;
        }

        unstuckTries++;
        strafeDir = -strafeDir;
        self.getJumpControl().jump();

        if (unstuckTries >= MAX_UNSTUCK_TRIES) {
            unstuckTries = 0;
            double a = self.getRandom().nextDouble() * Math.PI * 2.0;
            Vec3 detour = self.position().add(
                    Math.cos(a) * DETOUR_RANGE, 0, Math.sin(a) * DETOUR_RANGE);
            self.getNavigation().moveTo(detour.x, detour.y, detour.z, CHASE_SPEED);
            repathTimer = STUCK_TICKS;
            return;
        }

        repathTimer = 0;
    }

    private void updateStrafe() {
        if (--strafeTimer <= 0) {
            strafeDir = -strafeDir;
            strafeTimer = 20 + self.getRandom().nextInt(20);
        }
    }
}