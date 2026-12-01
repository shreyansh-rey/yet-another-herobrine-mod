package com.yan.herobrian.entity;

import com.yan.herobrian.ai.*;
import com.yan.herobrian.devtools.HBCommands;
import com.yan.herobrian.settings.Difficulty;
import com.yan.herobrian.settings.Settings;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import java.util.*;

public class HerobrianEntity extends Monster {

    public enum Gear { SWORD, AXE, MACE, BOW, FLINT_AND_STEEL, CHESTPLATE, ELYTRA, SPEAR, TNT, LAVA_BUCKET }

    public static final EntityDataAccessor<Integer> ANIM_STATE =
            SynchedEntityData.defineId(HerobrianEntity.class, EntityDataSerializers.INT);

    private final PvpBrain brain = new PvpBrain(this);
    private final EnumMap<Gear, ItemStack> arsenal = new EnumMap<>(Gear.class);

    private final Set<UUID> pacified = new HashSet<>();

    private final TargetPolicy policy = new TargetPolicy();
    private Difficulty appliedDifficulty = Settings.difficulty();
    private static final int OBSERVE_TICKS = 10;

    private static final Map<ResourceKey<Enchantment>, Integer> STD_ARMOR = Map.of(Enchantments.PROTECTION, 1);
    private static final Map<ResourceKey<Enchantment>, Integer> STD_SWORD = Map.of(Enchantments.SHARPNESS, 1);
    private static final Map<ResourceKey<Enchantment>, Integer> STD_BOW = Map.of(Enchantments.POWER, 2, Enchantments.FLAME, 1);
    private static final Map<ResourceKey<Enchantment>, Integer> STD_MACE = Map.of(Enchantments.DENSITY, 1, Enchantments.BREACH, 1, Enchantments.WIND_BURST, 1);
    private static final Map<ResourceKey<Enchantment>, Integer> STD_AXE = Map.of();

    private final ServerBossEvent bossBar = new ServerBossEvent(
            UUID.randomUUID(),
            Component.translatable("entity.herobrian.herobrian"),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.PROGRESS);

    public HerobrianEntity(EntityType<? extends HerobrianEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 125.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANIM_STATE, AnimationController.Anim.IDLE.ordinal());
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        equipArmor();
    }

    private void equipArmor() {
        var reg = level().registryAccess();
        setItemSlot(EquipmentSlot.HEAD, armor(Items.NETHERITE_HELMET, Items.DIAMOND_HELMET));
        setItemSlot(EquipmentSlot.CHEST, armor(Items.NETHERITE_CHESTPLATE, Items.DIAMOND_CHESTPLATE));
        setItemSlot(EquipmentSlot.LEGS, armor(Items.NETHERITE_LEGGINGS, Items.DIAMOND_LEGGINGS));
        setItemSlot(EquipmentSlot.FEET, armor(Items.NETHERITE_BOOTS, Items.DIAMOND_BOOTS));
        setItemSlot(EquipmentSlot.OFFHAND, Settings.difficulty().netheriteGear()
                ? HBCommands.godItem(Items.SHIELD, 1, reg)
                : new ItemStack(Items.SHIELD));

        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
            setDropChance(slot, 0F);
        }
    }

    private ItemStack armor(Item netherite, Item diamond) {
        var reg = level().registryAccess();
        return switch (Settings.difficulty()) {
            case HEROBRINE -> HBCommands.protArmor(netherite, reg);
            case STANDARD -> HBCommands.enchanted(netherite, 1, reg, STD_ARMOR);
            case EASY -> new ItemStack(diamond);
        };
    }

    private ItemStack weapon(Item netherite, Item diamond, Map<ResourceKey<Enchantment>, Integer> standard) {
        var reg = level().registryAccess();
        return switch (Settings.difficulty()) {
            case HEROBRINE -> HBCommands.godItem(netherite, 1, reg);
            case STANDARD -> HBCommands.enchanted(netherite, 1, reg, standard);
            case EASY -> new ItemStack(diamond);
        };
    }

    private void buildArsenal() {
        Difficulty d = Settings.difficulty();
        var reg = level().registryAccess();

        arsenal.put(Gear.SWORD, weapon(Items.NETHERITE_SWORD, Items.DIAMOND_SWORD, STD_SWORD));
        arsenal.put(Gear.AXE, weapon(Items.NETHERITE_AXE, Items.DIAMOND_AXE, STD_AXE));
        arsenal.put(Gear.MACE, weapon(Items.MACE, Items.MACE, STD_MACE));
        arsenal.put(Gear.BOW, weapon(Items.BOW, Items.BOW, STD_BOW));
        arsenal.put(Gear.FLINT_AND_STEEL, new ItemStack(Items.FLINT_AND_STEEL));
        arsenal.put(Gear.CHESTPLATE, armor(Items.NETHERITE_CHESTPLATE, Items.DIAMOND_CHESTPLATE));
        arsenal.put(Gear.ELYTRA, new ItemStack(Items.ELYTRA));

        if (d.lobAllowed()) {
            arsenal.put(Gear.SPEAR, HBCommands.godItem(Items.NETHERITE_SPEAR, 1, reg));
            arsenal.put(Gear.TNT, new ItemStack(Items.TNT));
        }
        if (d.lavaAllowed()) {
            arsenal.put(Gear.LAVA_BUCKET, new ItemStack(Items.LAVA_BUCKET));
        }
    }

    public ItemStack gear(Gear g) {
        if (arsenal.isEmpty()) buildArsenal();
        return arsenal.get(g);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                (entity, level) -> entity instanceof Player player && policy.playerAllowed(player)));

        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this, Mob.class, 10, true, false,
                (entity, level) -> entity instanceof Enemy
                        && !(entity instanceof HerobrianEntity)
                        && TargetPolicy.mobsAllowed()
                        && distanceToSqr(entity) <= Math.pow(Settings.detectionRadiusBlocks(), 2)
                        && ChaseController.onSurface(level, entity)));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);

        MobGrudge.provoke(level, this);

        for (UUID id : pacified) {
            if (level.getEntity(id) instanceof IronGolem g && g.getTarget() == this) g.setTarget(null);
        }

        if (Settings.difficulty() != appliedDifficulty) {
            appliedDifficulty = Settings.difficulty();
            arsenal.clear();
            equipArmor();
        }

        if (getItemBySlot(EquipmentSlot.HEAD).isEmpty()) equipArmor();

        syncFollowRange();
        if (tickCount % OBSERVE_TICKS == 0) policy.observe(level, this);

        if (getTarget() == null) {
            Player hunted = policy.hunted(level, this);
            if (hunted != null) setTarget(hunted);
        }

        brain.tick(level);
        refreshBossBar();
    }

    private void syncFollowRange() {
        AttributeInstance follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) follow.setBaseValue(TargetPolicy.followRange());
    }

    public void pacify(IronGolem golem) {
        pacified.add(golem.getUUID());
        if (golem.getTarget() == this) golem.setTarget(null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof IronGolem golem) {
            if (pacified.contains(golem.getUUID())) return false;
            brain.onGolemHit(golem);
        }
        policy.onDamaged(source.getEntity());
        float before = getHealth();
        boolean result = super.hurtServer(level, source, amount);
        brain.onDamaged(before - getHealth());
        return result;
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target != null && !policy.canTarget(target)) return;
        super.setTarget(target);
    }

    public boolean attackTarget(ServerLevel level, LivingEntity target) {
        return this.doHurtTarget(level, target);
    }

    public void onKilledPlayer(ServerLevel level, LivingEntity victim) {
        brain.onKill(level, victim);
    }

    private void refreshBossBar() {
        bossBar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    public void beginGlide() {
        setSharedFlag(7, true);
    }

    public void endGlide() {
        setSharedFlag(7, false);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        bossBar.removeAllPlayers();
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return false;
    }
}