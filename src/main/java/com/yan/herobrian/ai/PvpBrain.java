package com.yan.herobrian.ai;

import com.yan.herobrian.devtools.Debug;
import com.yan.herobrian.entity.HerobrianEntity;
import com.yan.herobrian.entity.HerobrianEntity.Gear;
import com.yan.herobrian.settings.Difficulty;
import com.yan.herobrian.settings.Settings;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class PvpBrain {

    public enum State { APPROACH, BACKSTAB, SHIELD_BREAK, RANGED, LOB }
    private enum Flight { NONE, LAUNCH, CLIMB, DIVE, RETREAT }
    private enum Leap { NONE, LAUNCH, RISE, FALL }

    private enum Special {
        TNT_LUNGE(47.0), OBSIDIAN(0.01), WIND_SMASH(47.0), LAVA(5.59), TNT_RUN(6.0);
        final double weight;
        Special(double weight) { this.weight = weight; }
    }

    public static final int REACTION_TICKS = 0;
    public static final double AIM_ERROR = 0.0;
    public static final double LEAD_TICKS = 2.0;
    public static final double REACH = 3.0;
    public static final double BACK_DOT = 0.5;
    public static final float EXPOSED_SCALE = 0.25F;
    public static final double RANGED_MIN = 6.0;
    public static final int BOW_DRAW_TICKS = 20;
    public static final float BOW_VELOCITY = 1.6F;
    public static final int WATER_HOLD_TICKS = 12;
    public static final int CLUTCH_HOLD_TICKS = 40;
    public static final int CLUTCH_HEIGHT = 6;
    public static final double FALL_SPEED = -0.7;
    public static final double SHOVE_RANGE = 6.0;
    public static final int HAZARD_RANGE = 3;
    public static final int VOID_DEPTH = 6;
    public static final int WIND_COOLDOWN = 40;
    public static final double WEB_MIN = 3.0;
    public static final double WEB_MAX = 7.0;
    public static final float WEB_CHANCE = 0.05F;
    public static final int WEB_COOLDOWN = 200;
    public static final int WEB_LIFE = 100;
    public static final int WEB_SPACING = 2;
    public static final double PEARL_MIN = 12.0;
    public static final float PEARL_CHANCE = 0.02F;
    public static final int PEARL_COOLDOWN = 200;
    public static final double PEARL_RING = 3.5;
    public static final int PEARL_TRIES = 8;
    public static final int PEARL_Y_TOL = 3;
    public static final double MACE_FALL = -0.3;
    public static final int SWORD_COOLDOWN = 13;
    public static final int AXE_COOLDOWN = 23;
    public static final int MACE_COOLDOWN = 33;
    public static final double LOOT_RANGE = 6.0;
    public static final int LOOT_BURN_TICKS = 200;
    public static final int FIRE_MAX = 8;

    public static final double FLIGHT_MIN = 8.0;
    public static final double FLIGHT_MAX = 30.0;
    public static final float FLIGHT_CHANCE = 0.03F;
    public static final int FLIGHT_COOLDOWN = 240;
    public static final int CLIMB_HEIGHT = 20;
    public static final int ROCKET_INTERVAL = 12;
    public static final int LAUNCH_TIMEOUT = 20;
    public static final int DIVE_TIMEOUT = 80;
    public static final int FLIGHT_MAX_TICKS = 300;

    public static final double SPRINT_RANGE = 4.0;
    public static final double LEAP_MIN = 2.0;
    public static final double LEAP_MAX = 14.0;
    public static final float LEAP_CHANCE = 0.06F;
    public static final int LEAP_COOLDOWN = 100;
    public static final int LEAP_LAUNCH_TIMEOUT = 10;
    public static final int LEAP_ASSIST_TICK = 3;
    public static final double LEAP_BOOST_Y = 0.85;
    public static final double LEAP_BOOST_XZ = 0.3;
    public static final int LEAP_MAX_TICKS = 100;
    public static final double LEAP_STEER = 0.06;
    public static final double LEAP_BEHIND = 1.5;
    public static final double SMASH_MIN_FALL = 1.5;
    public static final double LEAP_TNT_CHANCE = 0.01;
    public static final int LEAP_TNT_FUSE = 40;

    public static final int SPECIAL_MIN_TICKS = 100;
    public static final int SPECIAL_MAX_TICKS = 200;
    public static final int SPECIAL_PENDING_TIMEOUT = 100;
    public static final int COMBO_COOLDOWN = 12;
    public static final double OBSIDIAN_REACH = 4.0;
    public static final double LAVA_SPECIAL_REACH = 5.0;
    public static final double RUN_PLACE_RANGE = 4.0;
    public static final int RUN_FUSE = 60;
    public static final int RUN_TICKS = 60;
    public static final double LUNGE_EXTRA = 2.0;
    public static final int RETREAT_TIMEOUT = 120;
    public static final double LUNGE_CLEAR = 6.0;
    public static final int LUNGE_WAIT_MAX = 160;

    public static final float PANIC_FRACTION = 0.12F;
    public static final float PANIC_DECAY = 0.993F;
    public static final float PANIC_EXIT = 0.8F;
    public static final int PANIC_SPECIAL_TICKS = 40;
    public static final double PANIC_LUNGE_BOOST = 2.0;

    public static final int POPPY_RANGE = 40;
    public static final int POPPY_SCAN_TICKS = 40;
    public static final double POPPY_PICKUP = 2.0;
    public static final double GIVE_RANGE = 2.5;
    public static final double LAND_RANGE = 6.0;
    public static final double FLY_WALK_RANGE = 24.0;
    public static final double CRUISE_ABOVE = 20.0;
    public static final int QUEST_FETCH_TIMEOUT = 2400;
    public static final int QUEST_MAX_TICKS = 4800;

    public static final double LOB_MIN = 18.0;
    public static final double LOB_MAX = 24.0;
    public static final int LOB_COOLDOWN = 60;
    public static final int LOB_MIN_TICKS = 14;
    public static final double LOB_SPEED = 0.8;
    public static final double LOB_SPAWN = 1.5;
    public static final int LOB_FUSE_PAD = 4;

    public static final double TNT_GRAVITY = 0.04;

    public static final int LAVA_BURN_TICKS = 100;
    public static final int LAVA_RETREAT_TICKS = 60;
    public static final double LAVA_RETREAT_RANGE = 12.0;
    public static final int REFILL_SCAN = 20;
    public static final int REFILL_RANGE = 12;
    public static final int REFILL_DEPTH = 4;
    public static final double REFILL_REACH = 2.5;
    public static final double REFILL_SAFE = 8.0;

    private final HerobrianEntity self;
    private final ChaseController chase;
    private final AnimationController anim;
    private State state = State.APPROACH;
    private LivingEntity lastTarget;
    private int reactionTimer;
    private int attackCooldown;

    private boolean bucketFull = true;
    private int waterTicks;
    private BlockPos waterPos;
    private boolean clutch;

    private int windCooldown;
    private int webCooldown;
    private int webLife;
    private BlockPos webPos;
    private int pearlCooldown;

    private Flight flight = Flight.NONE;
    private int flightTicks;
    private int flightCooldown;
    private double diveTopY;

    private Leap leap = Leap.NONE;
    private int leapTicks;
    private int leapCooldown;

    private int lobCooldown;
    private boolean lavaFull = true;
    private int lavaRetreat;
    private BlockPos lavaPos;
    private BlockPos refillPos;
    private int refillScan;

    private enum Quest { NONE, WALK, TAKEOFF, FLY }

    private Quest quest = Quest.NONE;
    private UUID questGolem;
    private boolean haveFlower;
    private BlockPos poppyPos;
    private int poppyScan;
    private int questTicks;
    private Vec3 exploreDir = new Vec3(1, 0, 0);

    private Special pending;
    private int pendingTicks;
    private int specialTimer = SPECIAL_MIN_TICKS;
    private boolean lungeFlight;
    private int combo;
    private int runTicks;
    private BlockPos runPos;

    private float recentDamage;
    private float panicPeak;
    private boolean panic;

    private UUID waitTnt;
    private Vec3 waitPos;
    private int waitTicks;

    public PvpBrain(HerobrianEntity self) {
        this.self = self;
        this.chase = new ChaseController(self);
        this.anim = new AnimationController(self);
    }

    public void onDamaged(float dealt) {
        if (dealt <= 0) return;
        recentDamage += dealt;
        Debug.Log(String.format("damaged | dealt=%.1f | recent=%.1f | threshold=%.1f",
                dealt, recentDamage, self.getMaxHealth() * PANIC_FRACTION));
    }

    public void tick(ServerLevel level) {
        anim.tick();

        recentDamage *= PANIC_DECAY;
        float threshold = self.getMaxHealth() * PANIC_FRACTION;
        if (!panic && recentDamage >= threshold) {
            panic = true;
            panicPeak = recentDamage;
            Debug.Log("panic on | recent=" + recentDamage);
        } else if (panic) {
            panicPeak = Math.max(panicPeak, recentDamage);
            if (recentDamage <= panicPeak * PANIC_EXIT) {
                panic = false;
                panicPeak = 0F;
                Debug.Log("panic off");
            }
        }

        if (attackCooldown > 0) attackCooldown--;
        if (windCooldown > 0) windCooldown--;
        if (webCooldown > 0) webCooldown--;
        if (pearlCooldown > 0) pearlCooldown--;
        if (flightCooldown > 0) flightCooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (lobCooldown > 0) lobCooldown--;

        tickWebs(level);

        if (handleFire(level)) return;

        if (quest != Quest.NONE) {
            tickQuest(level);
            return;
        }

        if (runTicks > 0) {
            tickRun(level);
            return;
        }

        LivingEntity target = self.getTarget();
        if (target != null && target.isAlive()
                && self.distanceTo(target) > TargetPolicy.followRange() * 1.5) {
            self.setTarget(null);
            target = null;
        }
        if (target == null || !target.isAlive()) {
            if (lastTarget != null) {
                searchReset();
            }
            endFlight();
            endLeap();
            endWait();
            lastTarget = null;
            state = State.APPROACH;
            anim.endDraw();
            anim.setGuard(false);
            self.setSprinting(false);

            chase.setMode(ChaseController.Mode.SEARCH);
            chase.tickSearch(level);

            pending = null;
            return;
        }

        if (flight != Flight.NONE) {
            tickFlight(level, target);
            return;
        }

        if (leap != Leap.NONE) {
            tickLeap(level, target);
            return;
        }

        if (waitTnt != null) {
            tickWait(level, target);
            return;
        }

        if (target != lastTarget) {
            lastTarget = target;
            reactionTimer = REACTION_TICKS;
            pending = null;
            rollSpecialTimer();
        }

        if (reactionTimer > 0) {
            reactionTimer--;
            return;
        }

        if (lavaRetreat > 0) {
            retreatFromLava(level, target);
            return;
        }

        aim(target);

        double dist = self.distanceTo(target);
        if (dist > REFILL_SAFE && tickRefill(level)) return;

        if (tickSpecial(level, target, dist)) return;

        state = decide(target, dist);

        if (state != State.RANGED) anim.endDraw();

        if (tryFlight(target, dist)) return;
        if (tryLeap(level, target, dist)) return;

        tryShove(level, target, dist);
        if (state == State.APPROACH) {
            tryWeb(level, target, dist);
            tryPearl(level, target, dist);
        }

        Gear weapon = Gear.SWORD;
        switch (state) {
            case LOB -> {
                anim.setGuard(false);
                equip(Gear.SPEAR);
                self.setSprinting(false);
                chase.setMode(ChaseController.Mode.IDLE);
                if (lobCooldown == 0) lobTnt(level, target);
            }
            case RANGED -> {
                anim.setGuard(false);
                weapon = Gear.BOW;
                equip(weapon);
                self.setSprinting(false);
                chase.setMode(ChaseController.Mode.KITE);
                shoot(level, target);
            }
            case APPROACH -> {
                anim.setGuard(false);
                weapon = meleeGear();
                equip(weapon);
                self.setSprinting(dist > SPRINT_RANGE);
                chase.setMode(ChaseController.Mode.FLANK);
            }
            case SHIELD_BREAK -> {
                anim.setGuard(false);
                weapon = Gear.AXE;
                equip(weapon);
                self.setSprinting(dist > SPRINT_RANGE);
                chase.setMode(ChaseController.Mode.FLANK);
            }
            default -> {
                anim.setGuard(false);
                weapon = meleeGear();
                equip(weapon);
                self.setSprinting(dist > SPRINT_RANGE);
                chase.setMode(ChaseController.Mode.FLANK);
            }
        }

        chase.tick(target);

        if (state == State.BACKSTAB || state == State.SHIELD_BREAK) {
            tryHit(level, target, weapon);
        }
    }

    private boolean handleFire(ServerLevel level) {
        if (waterTicks > 0) {
            anim.endDraw();
            anim.setGuard(false);
            self.setSprinting(false);
            chase.setMode(ChaseController.Mode.IDLE);
            boolean landed = clutch && self.onGround();
            if (landed || --waterTicks <= 0) scoop(level);
            return true;
        }
        if (bucketFull && needsClutch(level) && place(level, true)) return true;
        if (bucketFull && self.isOnFire() && !self.isInWater() && place(level, false)) return true;
        return false;
    }

    private boolean needsClutch(ServerLevel level) {
        if (quest != Quest.NONE && self.isFallFlying()) return false;
        if (flight != Flight.NONE || leap != Leap.NONE) return false;
        if (self.onGround() || self.isInWater()) return false;
        if (self.getDeltaMovement().y > FALL_SPEED) return false;
        BlockPos p = self.blockPosition();
        for (int i = 1; i <= CLUTCH_HEIGHT; i++) {
            if (level.getBlockState(p.below(i)).isSolid()) return true;
        }
        return false;
    }

    private boolean place(ServerLevel level, boolean isClutch) {
        BlockPos pos = self.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) return false;

        endFlight();
        endLeap();
        anim.endDraw();
        anim.setGuard(false);
        chase.setMode(ChaseController.Mode.IDLE);
        self.clearFire();
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        waterPos = pos;
        waterTicks = isClutch ? CLUTCH_HOLD_TICKS : WATER_HOLD_TICKS;
        clutch = isClutch;
        bucketFull = false;
        anim.playWater();
        equipStack(new ItemStack(Items.BUCKET));
        return true;
    }

    private void scoop(ServerLevel level) {
        if (waterPos != null && level.getBlockState(waterPos).is(Blocks.WATER)) {
            level.setBlockAndUpdate(waterPos, Blocks.AIR.defaultBlockState());
        }
        waterPos = null;
        waterTicks = 0;
        clutch = false;
        bucketFull = true;
        anim.setIdle();
        equipStack(new ItemStack(Items.WATER_BUCKET));
    }

    private double facing(LivingEntity target) {
        Vec3 look = target.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0, look.z);
        Vec3 toSelf = new Vec3(self.getX() - target.getX(), 0, self.getZ() - target.getZ());
        if (flatLook.lengthSqr() < 1.0E-6 || toSelf.lengthSqr() < 1.0E-6) return 0;
        return flatLook.normalize().dot(toSelf.normalize());
    }

    private boolean isBehind(LivingEntity target) {
        return facing(target) <= -BACK_DOT;
    }

    private boolean isInFront(LivingEntity target) {
        return facing(target) >= BACK_DOT;
    }

    private boolean isExposed(LivingEntity target) {
        return target instanceof Player p && p.getAttackStrengthScale(0F) < EXPOSED_SCALE;
    }

    private boolean smash(ServerLevel level, LivingEntity target, double fall) {
        AttributeInstance atk = self.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk == null) return false;

        float bonus = (float) (fall <= 3.0 ? 4.0 * fall
                : fall <= 8.0 ? 12.0 + 2.0 * (fall - 3.0)
                : 22.0 + (fall - 8.0));
        DamageSource src = self.damageSources().mobAttack(self);
        bonus = EnchantmentHelper.modifyFallBasedDamage(level, self.gear(Gear.MACE), target, src, bonus);

        double base = atk.getBaseValue();
        atk.setBaseValue(base + bonus);
        anim.playMelee();
        boolean hit = self.attackTarget(level, target);
        if (hit) {
            attackCooldown = MACE_COOLDOWN;
            self.fallDistance = 0;
        }
        atk.setBaseValue(base);

        Debug.Log(String.format("mace smash | fall=%.1f | bonus=%.1f | hit=%b | target=%s",
                fall, bonus, hit, target.getName().getString()));
        return hit;
    }

    public void onGolemHit(IronGolem golem) {
        if (!Settings.difficulty().elytraAllowed()) return;
        if (quest != Quest.NONE || waterTicks > 0) return;

        endFlight();
        endLeap();
        endWait();
        anim.endDraw();
        anim.setGuard(false);
        self.setSprinting(false);
        chase.setMode(ChaseController.Mode.IDLE);
        questGolem = golem.getUUID();
        haveFlower = false;
        poppyPos = null;
        poppyScan = 0;
        questTicks = 0;
        double a = self.getRandom().nextDouble() * Math.PI * 2.0;
        exploreDir = new Vec3(Math.cos(a), 0, Math.sin(a));
        quest = Quest.WALK;
    }

    private void tickQuest(ServerLevel level) {
        if (!Settings.difficulty().elytraAllowed()) {
            endQuest();
            return;
        }
        chase.setMode(ChaseController.Mode.IDLE);

        self.setSprinting(false);
        anim.endDraw();
        anim.setGuard(false);
        questTicks++;

        if (!(level.getEntity(questGolem) instanceof IronGolem golem)
                || !golem.isAlive() || questTicks > QUEST_MAX_TICKS) {
            endQuest();
            return;
        }
        if (!haveFlower && questTicks > QUEST_FETCH_TIMEOUT) haveFlower = true;
        if (haveFlower) equipStack(new ItemStack(Items.POPPY));

        Vec3 dest;
        boolean exploring = false;
        if (haveFlower) {
            dest = golem.position();
        } else {
            if (poppyPos != null && !level.getBlockState(poppyPos).is(Blocks.POPPY)) poppyPos = null;
            if (poppyPos == null && --poppyScan <= 0) {
                poppyScan = POPPY_SCAN_TICKS;
                poppyPos = findPoppy(level);
            }
            if (poppyPos != null) {
                dest = Vec3.atBottomCenterOf(poppyPos);
            } else {
                exploring = true;
                dest = self.position().add(exploreDir.scale(48.0));
            }
        }
        double hd = Math.hypot(dest.x - self.getX(), dest.z - self.getZ());

        switch (quest) {
            case WALK -> {
                if (exploring || hd > FLY_WALK_RANGE) {
                    equipChest(self.gear(Gear.ELYTRA));
                    quest = Quest.TAKEOFF;
                    return;
                }
                if (haveFlower) {
                    if (self.distanceTo(golem) <= GIVE_RANGE) giveFlower(golem);
                    else chase.goTo(dest, 1.3);
                } else if (self.position().distanceTo(dest) <= POPPY_PICKUP) {
                    level.destroyBlock(poppyPos, false);
                    poppyPos = null;
                    haveFlower = true;
                    anim.playMelee();
                } else {
                    chase.goTo(dest, 1.3);
                }
            }
            case TAKEOFF -> {
                equipChest(self.gear(Gear.ELYTRA));
                if (self.onGround()) {
                    if (questTicks % 10 == 0) self.getJumpControl().jump();
                } else {
                    self.beginGlide();
                    quest = Quest.FLY;
                }
            }
            case FLY -> {
                if (!self.isFallFlying()) {
                    if (self.onGround()) {
                        equipChest(self.gear(Gear.CHESTPLATE));
                        quest = Quest.WALK;
                    } else {
                        quest = Quest.TAKEOFF;
                    }
                    return;
                }
                if (!exploring && hd <= LAND_RANGE) {
                    self.endGlide();
                    equipChest(self.gear(Gear.CHESTPLATE));
                    quest = Quest.WALK;
                    return;
                }
                double aimY;
                if (exploring) {
                    BlockPos col = self.blockPosition();
                    aimY = (level.hasChunkAt(col)
                            ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col).getY()
                            : col.getY()) + CRUISE_ABOVE;
                } else {
                    aimY = dest.y + Math.min(hd * 0.4, CRUISE_ABOVE);
                }
                self.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(dest.x, aimY, dest.z));
                if (questTicks % ROCKET_INTERVAL == 0 && (exploring || hd > 12.0)) fireRocket(level);
            }
            default -> {}
        }
    }

    private BlockPos findPoppy(ServerLevel level) {
        BlockPos o = self.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -POPPY_RANGE; dx <= POPPY_RANGE; dx++) {
            for (int dz = -POPPY_RANGE; dz <= POPPY_RANGE; dz++) {
                BlockPos col = new BlockPos(o.getX() + dx, 0, o.getZ() + dz);
                if (!level.hasChunkAt(col)) continue;
                BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
                if (!level.getBlockState(p).is(Blocks.POPPY)) continue;
                double d = p.distSqr(o);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
        }
        return best;
    }

    private void giveFlower(IronGolem golem) {
        golem.offerFlower(true);
        self.pacify(golem);
        anim.playMelee();
        Debug.Log(String.format("poppy given | ticks=%d", questTicks));
        endQuest();
    }

    private void endQuest() {
        quest = Quest.NONE;
        questGolem = null;
        haveFlower = false;
        poppyPos = null;
        self.endGlide();
        equipChest(self.gear(Gear.CHESTPLATE));
        equip(Gear.SWORD);
    }

    private boolean tryLeap(ServerLevel level, LivingEntity target, double dist) {
        if (!Settings.difficulty().maceAllowed()) return false;
        if (leapCooldown > 0 || dist < LEAP_MIN || dist > LEAP_MAX) return false;
        if (self.getRandom().nextFloat() > LEAP_CHANCE) return false;
        return startLeap(level, target, 0);
    }

    private boolean startLeap(ServerLevel level, LivingEntity target, int combos) {
        if (!Settings.difficulty().maceAllowed()) return false;
        if (!self.onGround() || self.isInWater()) return false;
        if (!self.hasLineOfSight(target)) return false;
        if (!spawnWindCharge(level, self.position(), new Vec3(0, -1, 0))) return false;

        anim.endDraw();
        anim.setGuard(false);
        self.setSprinting(false);
        chase.setMode(ChaseController.Mode.IDLE);
        equip(Gear.MACE);
        anim.playMelee();

        leap = Leap.LAUNCH;
        leapTicks = 0;
        leapCooldown = LEAP_COOLDOWN;
        combo = combos;
        return true;
    }

    private void tickLeap(ServerLevel level, LivingEntity target) {
        chase.setMode(ChaseController.Mode.IDLE);
        self.setSprinting(false);
        if (++leapTicks > LEAP_MAX_TICKS) {
            endLeap();
            return;
        }

        self.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        steerToward(behindPoint(target));

        switch (leap) {
            case LAUNCH -> {
                if (!self.onGround()) leap = Leap.RISE;
                else if (leapTicks == LEAP_ASSIST_TICK) leapBoost(target);
                else if (leapTicks > LEAP_LAUNCH_TIMEOUT) endLeap();
            }
            case RISE -> {
                if (self.getDeltaMovement().y < 0) {
                    leap = Leap.FALL;
                    if (self.getRandom().nextDouble() < LEAP_TNT_CHANCE) {
                        PrimedTnt tnt = new PrimedTnt(level,
                                self.getX(), self.getY(), self.getZ(), self);
                        tnt.setFuse(LEAP_TNT_FUSE);
                        tnt.setDeltaMovement(0, -0.3, 0);
                        level.addFreshEntity(tnt);
                    }
                }
            }
            case FALL -> {
                if (self.onGround() || self.isInWater()) {
                    endLeap();
                    return;
                }
                if (self.distanceTo(target) <= REACH + 0.5
                        && self.fallDistance > SMASH_MIN_FALL
                        && attackCooldown == 0) {
                    boolean hit = smash(level, target, self.fallDistance);
                    if (hit && combo > 0) {
                        combo--;
                        attackCooldown = COMBO_COOLDOWN;
                        leapTicks = 0;
                        Vec3 dm = self.getDeltaMovement();
                        self.setDeltaMovement(dm.x, LEAP_BOOST_Y, dm.z);
                        leap = Leap.RISE;
                    } else {
                        endLeap();
                    }
                }
            }
            default -> {}
        }
    }

    private Vec3 behindPoint(LivingEntity target) {
        Vec3 look = target.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 back;
        if (flat.lengthSqr() < 1.0E-6) {
            Vec3 away = new Vec3(self.getX() - target.getX(), 0, self.getZ() - target.getZ());
            back = away.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : away.normalize();
        } else {
            back = flat.normalize().scale(-1);
        }
        return target.position()
                .add(target.getDeltaMovement().scale(LEAD_TICKS))
                .add(back.scale(LEAP_BEHIND));
    }

    private void leapBoost(LivingEntity target) {
        Vec3 d = behindPoint(target).subtract(self.position());
        Vec3 h = new Vec3(d.x, 0, d.z);
        Vec3 push = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize().scale(LEAP_BOOST_XZ);
        self.setDeltaMovement(push.x, LEAP_BOOST_Y, push.z);
    }

    private void steerToward(Vec3 p) {
        Vec3 d = new Vec3(p.x - self.getX(), 0, p.z - self.getZ());
        if (d.lengthSqr() < 1.0E-4) return;
        self.setDeltaMovement(self.getDeltaMovement().add(d.normalize().scale(LEAP_STEER)));
    }

    private void endLeap() {
        leap = Leap.NONE;
        combo = 0;
        leapTicks = 0;
    }

    private boolean spawnWindCharge(ServerLevel level, Vec3 start, Vec3 dir) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(
                Registries.ENTITY_TYPE,
                Identifier.withDefaultNamespace("wind_charge"));
        var holder = level.registryAccess()
                .lookupOrThrow(Registries.ENTITY_TYPE)
                .get(key)
                .orElse(null);
        if (holder == null) return false;

        Entity raw = holder.value().create(level, EntitySpawnReason.STRUCTURE);
        if (!(raw instanceof Projectile charge)) return false;

        charge.setOwner(self);
        charge.setPos(start.x, start.y + 0.1, start.z);
        charge.shoot(dir.x, dir.y, dir.z, 1.5F, 0F);
        level.addFreshEntity(charge);
        return true;
    }

    private boolean tryFlight(LivingEntity target, double dist) {
        if (!Settings.difficulty().elytraAllowed()) return false;
        if (flightCooldown > 0 || dist < FLIGHT_MIN) return false;

        boolean elytraChase = Settings.difficulty().lobAllowed() && dist > LOB_MAX;

        if (!elytraChase && dist > FLIGHT_MAX) return false;
        if (!self.onGround() || self.isInWater()) return false;
        if (!elytraChase && self.getRandom().nextFloat() > FLIGHT_CHANCE) return false;

        anim.endDraw();
        anim.setGuard(false);
        self.setSprinting(false);
        chase.setMode(ChaseController.Mode.IDLE);
        equipChest(self.gear(Gear.ELYTRA));
        self.getJumpControl().jump();
        flight = Flight.LAUNCH;
        flightTicks = 0;
        return true;
    }

    private void tickFlight(ServerLevel level, LivingEntity target) {
        if (!Settings.difficulty().elytraAllowed()) {
            endFlight();
            return;
        }
        chase.setMode(ChaseController.Mode.IDLE);

        self.setSprinting(false);
        if (++flightTicks > FLIGHT_MAX_TICKS) {
            endFlight();
            return;
        }

        switch (flight) {
            case LAUNCH -> {
                if (self.onGround()) {
                    if (flightTicks > LAUNCH_TIMEOUT) endFlight();
                    return;
                }
                self.beginGlide();
                flight = lungeFlight ? Flight.RETREAT : Flight.CLIMB;
                flightTicks = 0;
            }
            case RETREAT -> {
                if (!self.isFallFlying() || flightTicks > RETREAT_TIMEOUT) {
                    endFlight();
                    return;
                }
                Vec3 away = new Vec3(self.getX() - target.getX(), 0, self.getZ() - target.getZ());
                away = away.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : away.normalize();
                self.lookAt(EntityAnchorArgument.Anchor.EYES,
                        new Vec3(self.getX() + away.x * 40, self.getY() + 8, self.getZ() + away.z * 40));
                if (flightTicks % ROCKET_INTERVAL == 0) fireRocket(level);

                double d = self.distanceTo(target);
                if (d >= LOB_MIN + LUNGE_EXTRA && self.hasLineOfSight(target)) {
                    equip(Gear.SPEAR);
                    PrimedTnt tnt = lobTnt(level, target);
                    endFlight();
                    beginWait(tnt, target);
                }
            }
            case CLIMB -> {
                if (!self.isFallFlying()) {
                    endFlight();
                    return;
                }
                double goalY = climbGoal(level, target);
                self.lookAt(EntityAnchorArgument.Anchor.EYES,
                        new Vec3(target.getX(), goalY + 4.0, target.getZ()));
                if (flightTicks % ROCKET_INTERVAL == 0) fireRocket(level);
                if (self.getY() >= goalY) {
                    flight = Flight.DIVE;
                    flightTicks = 0;
                    diveTopY = self.getY();
                    equip(Gear.MACE);
                }
            }
            case DIVE -> {
                if (!self.isFallFlying() || self.onGround()) {
                    endFlight();
                    return;
                }
                self.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
                if (self.distanceTo(target) <= REACH + 0.5
                        && attackCooldown == 0
                        && isBehind(target)) {
                    smash(level, target, Math.max(0.0, diveTopY - self.getY()));
                    endFlight();
                    return;
                }
                if (flightTicks > DIVE_TIMEOUT) endFlight();
            }
            default -> {}
        }
    }

    private double climbGoal(ServerLevel level, LivingEntity target) {
        return Math.min(target.getY() + CLIMB_HEIGHT, level.getMaxY() - 8);
    }

    private void fireRocket(ServerLevel level) {
        level.addFreshEntity(new FireworkRocketEntity(
                level, new ItemStack(Items.FIREWORK_ROCKET), self));
    }

    private void endFlight() {
        if (flight == Flight.NONE) return;
        lungeFlight = false;
        flight = Flight.NONE;
        flightTicks = 0;
        self.endGlide();
        equipChest(self.gear(Gear.CHESTPLATE));
        flightCooldown = FLIGHT_COOLDOWN;
    }

    private void beginWait(PrimedTnt tnt, LivingEntity target) {
        if (tnt == null) return;
        waitTnt = tnt.getUUID();
        waitPos = target.position();
        waitTicks = 0;
    }

    private void endWait() {
        waitTnt = null;
        waitPos = null;
        waitTicks = 0;
    }

    private void tickWait(ServerLevel level, LivingEntity target) {
        waitTicks++;
        Entity tnt = level.getEntity(waitTnt);
        boolean exploded = tnt == null || !tnt.isAlive();
        boolean cleared = waitPos != null && target.position().distanceTo(waitPos) > LUNGE_CLEAR;
        if (exploded || cleared || waitTicks > LUNGE_WAIT_MAX) {
            Debug.Log(String.format("lunge wait end | exploded=%b | cleared=%b | ticks=%d",
                    exploded, cleared, waitTicks));
            endWait();
            return;
        }

        aim(target);
        anim.setGuard(false);
        self.setSprinting(false);
        equip(Gear.BOW);

        double dist = self.distanceTo(target);
        if (dist < ChaseController.KITE_DIST) {
            chase.setMode(ChaseController.Mode.KITE);
            chase.tick(target);
        } else {
            chase.setMode(ChaseController.Mode.IDLE);
        }
        shoot(level, target);
    }

    public void onKill(ServerLevel level, LivingEntity victim) {
        endFlight();
        endLeap();
        endWait();
        anim.endDraw();
        anim.setGuard(false);
        chase.setMode(ChaseController.Mode.IDLE);
        self.setSprinting(false);
        equip(Gear.FLINT_AND_STEEL);
        anim.playMelee();

        AABB area = victim.getBoundingBox().inflate(LOOT_RANGE);
        int lit = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            item.setRemainingFireTicks(LOOT_BURN_TICKS);
            BlockPos ip = item.blockPosition();
            if (lit < FIRE_MAX
                    && level.getBlockState(ip).canBeReplaced()
                    && level.getBlockState(ip.below()).isSolid()) {
                level.setBlockAndUpdate(ip, Blocks.FIRE.defaultBlockState());
                lit++;
            }
        }

        level.playSound(null, victim.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 1F);
        Debug.Log(String.format("loot burned | victim=%s | fires=%d", victim.getName().getString(), lit));
    }

    private void tryPearl(ServerLevel level, LivingEntity target, double dist) {
        if (pearlCooldown > 0 || dist < PEARL_MIN) return;
        if (self.getRandom().nextFloat() > PEARL_CHANCE) return;

        BlockPos spot = findPearlSpot(level, target);
        if (spot == null) return;

        anim.playMelee();
        level.playSound(null, self.blockPosition(), SoundEvents.ENDER_PEARL_THROW, SoundSource.HOSTILE, 1F, 1F);
        chase.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        level.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1F, 1F);
        pearlCooldown = PEARL_COOLDOWN;
    }

    private BlockPos findPearlSpot(ServerLevel level, LivingEntity target) {
        for (int i = 0; i < PEARL_TRIES; i++) {
            double a = self.getRandom().nextDouble() * Math.PI * 2.0;
            int x = Mth.floor(target.getX() + Math.cos(a) * PEARL_RING);
            int z = Mth.floor(target.getZ() + Math.sin(a) * PEARL_RING);
            BlockPos spot = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(spot.getY() - target.getY()) > PEARL_Y_TOL) continue;
            if (!level.getFluidState(spot).isEmpty()) continue;
            if (!level.getBlockState(spot.below()).isSolid()) continue;
            if (!level.getBlockState(spot.above()).isAir()) continue;
            return spot;
        }
        return null;
    }

    private void tryShove(ServerLevel level, LivingEntity target, double dist) {
        if (windCooldown > 0 || dist > SHOVE_RANGE || !self.hasLineOfSight(target)) return;
        if (!target.onGround()) return;

        Vec3 toTarget = new Vec3(target.getX() - self.getX(), 0, target.getZ() - self.getZ()).normalize();
        Vec3 doom = findHazardDir(level, target);
        if (doom != null && doom.dot(toTarget) > 0.5) {
            fireShove(level, target, doom);
        }
    }

    private Vec3 findHazardDir(ServerLevel level, LivingEntity target) {
        BlockPos origin = target.blockPosition();
        Vec3 best = null;
        double bestDist = HAZARD_RANGE + 1.0;
        for (int dx = -HAZARD_RANGE; dx <= HAZARD_RANGE; dx++) {
            for (int dz = -HAZARD_RANGE; dz <= HAZARD_RANGE; dz++) {
                if (dx == 0 && dz == 0) continue;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= bestDist) continue;
                BlockPos p = origin.offset(dx, 0, dz);
                if (isLava(level, p) || isVoid(level, p)) {
                    bestDist = d;
                    best = new Vec3(dx, 0, dz).normalize();
                }
            }
        }
        return best;
    }

    private boolean isLava(ServerLevel level, BlockPos p) {
        return level.getFluidState(p).is(FluidTags.LAVA)
                || level.getFluidState(p.below()).is(FluidTags.LAVA);
    }

    private boolean isVoid(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).isAir()) return false;
        for (int i = 1; i <= VOID_DEPTH; i++) {
            if (level.getBlockState(p.below(i)).isSolid()) return false;
        }
        return true;
    }

    private void fireShove(ServerLevel level, LivingEntity target, Vec3 push) {
        Vec3 start = target.position()
                .add(0, target.getBbHeight() * 0.5, 0)
                .subtract(push.scale(0.8));
        if (spawnWindCharge(level, start.subtract(0, 0.1, 0), push)) {
            windCooldown = WIND_COOLDOWN;
        }
    }

    private void tryWeb(ServerLevel level, LivingEntity target, double dist) {
        if (webCooldown > 0 || webPos != null) return;
        if (dist < WEB_MIN || dist > WEB_MAX || !self.hasLineOfSight(target)) return;
        if (!target.onGround()) return;
        if (self.getRandom().nextFloat() > WEB_CHANCE) return;

        BlockPos pos = target.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) return;
        if (hasNearbyWeb(level, pos)) return;

        level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
        webPos = pos;
        webLife = WEB_LIFE;
        webCooldown = WEB_COOLDOWN;
    }

    private boolean hasNearbyWeb(ServerLevel level, BlockPos center) {
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-WEB_SPACING, -1, -WEB_SPACING),
                center.offset(WEB_SPACING, 1, WEB_SPACING))) {
            if (level.getBlockState(p).is(Blocks.COBWEB)) return true;
        }
        return false;
    }

    private void tickWebs(ServerLevel level) {
        if (webPos == null) return;
        if (--webLife <= 0) {
            if (level.getBlockState(webPos).is(Blocks.COBWEB)) {
                level.setBlockAndUpdate(webPos, Blocks.AIR.defaultBlockState());
            }
            webPos = null;
        }
    }

    private State decide(LivingEntity target, double dist) {
        if (lobBand(target, dist)) return State.LOB;
        if (panic) return State.RANGED;
        if (dist >= RANGED_MIN && self.hasLineOfSight(target)) return State.RANGED;
        if (!isBehind(target)) return State.APPROACH;
        if (target.isBlocking()) return State.SHIELD_BREAK;
        return State.BACKSTAB;
    }

    private boolean lobBand(LivingEntity target, double dist) {
        return Settings.difficulty().lobAllowed()
                && dist >= LOB_MIN
                && dist <= LOB_MAX
                && self.hasLineOfSight(target);
    }

    private Gear meleeGear() {
        if (Settings.difficulty().maceAllowed()
                && !self.onGround() && self.getDeltaMovement().y < MACE_FALL) {
            return Gear.MACE;
        }
        return Gear.SWORD;
    }

    private void aim(LivingEntity target) {
        Vec3 p = target.getEyePosition().add(target.getDeltaMovement().scale(LEAD_TICKS));
        if (AIM_ERROR > 0.0) {
            var r = self.getRandom();
            p = p.add(
                    r.nextGaussian() * AIM_ERROR,
                    r.nextGaussian() * AIM_ERROR,
                    r.nextGaussian() * AIM_ERROR);
        }
        self.lookAt(EntityAnchorArgument.Anchor.EYES, p);
    }

    private void tryHit(ServerLevel level, LivingEntity target, Gear weapon) {
        if (attackCooldown > 0) return;
        if (self.distanceTo(target) > REACH) return;
        if (!isBehind(target)) return;
        if (!self.hasLineOfSight(target)) return;

        anim.playMelee();
        if (self.attackTarget(level, target)) {
            attackCooldown = cooldownFor(weapon);
            self.setSprinting(false);
        }
    }

    private static int cooldownFor(Gear weapon) {
        return switch (weapon) {
            case AXE -> AXE_COOLDOWN;
            case MACE -> MACE_COOLDOWN;
            default -> SWORD_COOLDOWN;
        };
    }

    private void shoot(ServerLevel level, LivingEntity target) {
        if (!self.hasLineOfSight(target)) {
            anim.endDraw();
            return;
        }

        anim.beginDraw();
        if (anim.tickDraw(BOW_DRAW_TICKS)) {
            fire(level, target);
            anim.release();
        }
    }

    private void fire(ServerLevel level, LivingEntity target) {
        var arrow = ProjectileUtil.getMobArrow(
                self, new ItemStack(Items.ARROW), 1.0F, self.gear(Gear.BOW));

        double dx = target.getX() - self.getX();
        double dz = target.getZ() - self.getZ();
        double dy = target.getEyeY() - arrow.getY();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horiz * 0.2, dz, BOW_VELOCITY, 0F);
        level.addFreshEntity(arrow);
    }

    private void equip(Gear g) {
        equipStack(self.gear(g));
    }

    private void equipStack(ItemStack stack) {
        if (self.getMainHandItem().getItem() != stack.getItem()) {
            self.setItemSlot(EquipmentSlot.MAINHAND, stack);
            self.setDropChance(EquipmentSlot.MAINHAND, 0F);
        }
    }

    private void equipChest(ItemStack stack) {
        if (self.getItemBySlot(EquipmentSlot.CHEST).getItem() != stack.getItem()) {
            self.setItemSlot(EquipmentSlot.CHEST, stack);
            self.setDropChance(EquipmentSlot.CHEST, 0F);
        }
    }

    private void searchReset() {
        lavaRetreat = 0;
        runTicks = 0;
        runPos = null;
        panic = false;
        panicPeak = 0F;
        recentDamage = 0F;
        refillPos = null;
        self.getNavigation().stop();
        chase.setMode(ChaseController.Mode.IDLE);
    }

    private PrimedTnt lobTnt(ServerLevel level, LivingEntity target) {
        Vec3 flat = new Vec3(target.getX() - self.getX(), 0, target.getZ() - self.getZ());
        if (flat.lengthSqr() < 1.0E-6) return null;
        Vec3 dir = flat.normalize();

        BlockPos spot = BlockPos.containing(
                self.getX() + dir.x * LOB_SPAWN, self.getY(), self.getZ() + dir.z * LOB_SPAWN);
        if (!level.getBlockState(spot).canBeReplaced()) return null;

        level.playSound(null, spot, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 1F);
        PrimedTnt charge = new PrimedTnt(level,
                spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, self);

        double dx = target.getX() - charge.getX();
        double dz = target.getZ() - charge.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        double t = Math.max(LOB_MIN_TICKS, horiz / LOB_SPEED);
        double ty = target.getY() + target.getBbHeight() * 0.5;
        double vy = (ty - charge.getY() + 0.5 * TNT_GRAVITY * t * t) / t;
        charge.setDeltaMovement(dx / t, vy, dz / t);
        charge.setFuse((int) Math.ceil(t) + LOB_FUSE_PAD);

        level.addFreshEntity(charge);
        anim.playMelee();
        lobCooldown = LOB_COOLDOWN;
        return charge;
    }

    private void lavaDrop(ServerLevel level, LivingEntity target) {
        BlockPos at = target.blockPosition();
        if (!level.getBlockState(at).canBeReplaced()) return;

        equip(Gear.LAVA_BUCKET);
        level.setBlockAndUpdate(at, Blocks.LAVA.defaultBlockState());
        target.setRemainingFireTicks(LAVA_BURN_TICKS);
        level.playSound(null, at, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1F, 1F);

        lavaFull = false;
        lavaPos = at;
        lavaRetreat = LAVA_RETREAT_TICKS;
        Debug.Log(String.format("lava drop | target=%s", target.getName().getString()));
    }

    private void retreatFromLava(ServerLevel level, LivingEntity target) {
        lavaRetreat--;
        aim(target);
        anim.setGuard(false);
        self.setSprinting(false);
        equip(Gear.BOW);
        chase.goTo(awayFrom(lavaPos), ChaseController.CHASE_SPEED);
        shoot(level, target);
    }

    private Vec3 awayFrom(BlockPos pos) {
        Vec3 d = new Vec3(self.getX() - (pos.getX() + 0.5), 0, self.getZ() - (pos.getZ() + 0.5));
        if (d.lengthSqr() < 1.0E-6) d = new Vec3(1, 0, 0);
        return self.position().add(d.normalize().scale(LAVA_RETREAT_RANGE));
    }

    private boolean tickRefill(ServerLevel level) {
        if (!Settings.difficulty().lavaAllowed() || (lavaFull && bucketFull)) {
            refillPos = null;
            return false;
        }

        boolean lava = !lavaFull;
        if (refillPos == null || !isSource(level, refillPos, lava)) {
            refillPos = null;
            if (--refillScan > 0) return false;
            refillScan = REFILL_SCAN;
            refillPos = findSource(level, lava);
            if (refillPos == null) return false;
        }

        Vec3 goal = Vec3.atCenterOf(refillPos);
        if (self.position().distanceTo(goal) <= REFILL_REACH) {
            level.setBlockAndUpdate(refillPos, Blocks.AIR.defaultBlockState());
            level.playSound(null, refillPos,
                    lava ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL,
                    SoundSource.BLOCKS, 1F, 1F);
            if (lava) lavaFull = true;
            else bucketFull = true;
            refillPos = null;
            return true;
        }

        chase.goTo(goal, ChaseController.CHASE_SPEED);
        return true;
    }

    private BlockPos findSource(ServerLevel level, boolean lava) {
        BlockPos o = self.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                o.offset(-REFILL_RANGE, -REFILL_DEPTH, -REFILL_RANGE),
                o.offset(REFILL_RANGE, REFILL_DEPTH, REFILL_RANGE))) {
            if (!isSource(level, p, lava)) continue;
            double d = p.distSqr(o);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    private static boolean isSource(ServerLevel level, BlockPos p, boolean lava) {
        FluidState f = level.getFluidState(p);
        return f.isSource() && f.is(lava ? FluidTags.LAVA : FluidTags.WATER);
    }

    private void rollSpecialTimer() {
        specialTimer = SPECIAL_MIN_TICKS
                + self.getRandom().nextInt(SPECIAL_MAX_TICKS - SPECIAL_MIN_TICKS + 1);
    }

    private void endSpecial() {
        pending = null;
        rollSpecialTimer();
    }

    private boolean available(Special s, Difficulty d) {
        return switch (s) {
            case TNT_LUNGE -> d.lobAllowed() && d.elytraAllowed();
            case OBSIDIAN -> d.lavaAllowed() && lavaFull && bucketFull;
            case WIND_SMASH -> d.maceAllowed();
            case LAVA -> d.lavaAllowed() && lavaFull;
            case TNT_RUN -> d.lobAllowed();
        };
    }

    private double weightOf(Special s) {
        return panic && s == Special.TNT_LUNGE ? s.weight * PANIC_LUNGE_BOOST : s.weight;
    }

    private Special pickSpecial() {
        Difficulty d = Settings.difficulty();
        double total = 0;
        for (Special s : Special.values()) {
            if (available(s, d)) total += weightOf(s);
        }
        if (total <= 0) return null;

        double roll = self.getRandom().nextDouble() * total;
        Special last = null;
        for (Special s : Special.values()) {
            if (!available(s, d)) continue;
            last = s;
            roll -= weightOf(s);
            if (roll < 0) return s;
        }
        return last;
    }

    private boolean tickSpecial(ServerLevel level, LivingEntity target, double dist) {
        if (pending == null) {
            if (panic && specialTimer > PANIC_SPECIAL_TICKS) specialTimer = PANIC_SPECIAL_TICKS;
            if (--specialTimer > 0) return false;
            pending = pickSpecial();
            pendingTicks = 0;
            if (pending == null) {
                rollSpecialTimer();
                return false;
            }
            Debug.Log("special picked | " + pending);
        }
        if (++pendingTicks > SPECIAL_PENDING_TIMEOUT || !available(pending, Settings.difficulty())) {
            endSpecial();
            return false;
        }

        boolean los = self.hasLineOfSight(target);
        switch (pending) {
            case WIND_SMASH -> {
                if (dist > LEAP_MAX) return false;
                int combos = Settings.difficulty() == Difficulty.HEROBRINE ? 1 : 0;
                if (!startLeap(level, target, combos)) return false;
                endSpecial();
                return true;
            }
            case TNT_LUNGE -> {
                if (dist > LOB_MAX) return false;
                if (dist >= LOB_MIN) {
                    if (!los) return false;
                    anim.endDraw();
                    anim.setGuard(false);
                    self.setSprinting(false);
                    chase.setMode(ChaseController.Mode.IDLE);
                    equip(Gear.SPEAR);
                    PrimedTnt tnt = lobTnt(level, target);
                    beginWait(tnt, target);
                    endSpecial();
                    return true;
                }
                if (!self.onGround() || self.isInWater()) return false;
                anim.endDraw();
                anim.setGuard(false);
                self.setSprinting(false);
                chase.setMode(ChaseController.Mode.IDLE);
                equipChest(self.gear(Gear.ELYTRA));
                self.getJumpControl().jump();
                flight = Flight.LAUNCH;
                flightTicks = 0;
                lungeFlight = true;
                endSpecial();
                return true;
            }
            case LAVA -> {
                if (dist > LAVA_SPECIAL_REACH || !los) return false;
                lavaDrop(level, target);
                endSpecial();
                return true;
            }
            case OBSIDIAN -> {
                if (dist > OBSIDIAN_REACH || !los) return false;
                obsidianTrap(level, target);
                endSpecial();
                return true;
            }
            case TNT_RUN -> {
                if (dist > RUN_PLACE_RANGE) return false;
                tntRun(level, target);
                endSpecial();
                return true;
            }
        }
        return false;
    }

    private void tntRun(ServerLevel level, LivingEntity target) {
        Vec3 flat = new Vec3(target.getX() - self.getX(), 0, target.getZ() - self.getZ());
        Vec3 dir = flat.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : flat.normalize();

        PrimedTnt tnt = new PrimedTnt(level,
                self.getX() + dir.x, self.getY(), self.getZ() + dir.z, self);
        tnt.setFuse(RUN_FUSE);
        level.addFreshEntity(tnt);
        level.playSound(null, self.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 1F);

        equip(Gear.FLINT_AND_STEEL);
        anim.playMelee();
        anim.setGuard(false);
        chase.setMode(ChaseController.Mode.IDLE);
        runPos = tnt.blockPosition();
        runTicks = RUN_TICKS;
        Debug.Log("tnt run | target=" + target.getName().getString());
    }

    private void tickRun(ServerLevel level) {
        runTicks--;
        anim.endDraw();
        anim.setGuard(false);
        self.setSprinting(true);
        chase.goTo(awayFrom(runPos), ChaseController.FLANK_SPEED);
        if (runTicks <= 0) {
            self.setSprinting(false);
            runPos = null;
        }
    }

    private void obsidianTrap(ServerLevel level, LivingEntity target) {
        BlockPos face = BlockPos.containing(target.getEyePosition());
        BlockPos above = face.above();
        if (!level.getBlockState(face).canBeReplaced()) return;
        if (!level.getBlockState(above).canBeReplaced()) return;

        equip(Gear.LAVA_BUCKET);
        level.setBlockAndUpdate(face, Blocks.LAVA.defaultBlockState());
        level.setBlockAndUpdate(above, Blocks.WATER.defaultBlockState());
        level.playSound(null, face, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1F, 1F);

        lavaFull = false;
        bucketFull = false;
        lavaPos = face;
        Debug.Log(String.format("obsidian trap | target=%s", target.getName().getString()));
    }
}