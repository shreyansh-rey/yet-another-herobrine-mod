package com.yan.herobrian.entity;

import com.yan.herobrian.ai.AnimationController;
import com.yan.herobrian.ai.ChaseController;
import com.yan.herobrian.ai.MobGrudge;
import com.yan.herobrian.ai.PvpBrain;
import com.yan.herobrian.devtools.HBCommands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class HerobrianEntity extends Monster {

    public enum Gear { SWORD, AXE, MACE, BOW, FLINT_AND_STEEL, CHESTPLATE, ELYTRA }

    public static final EntityDataAccessor<Integer> ANIM_STATE =
            SynchedEntityData.defineId(HerobrianEntity.class, EntityDataSerializers.INT);

    private final PvpBrain brain = new PvpBrain(this);
    private final EnumMap<Gear, ItemStack> arsenal = new EnumMap<>(Gear.class);

    private final Set<UUID> pacified = new HashSet<>();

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
        setItemSlot(EquipmentSlot.HEAD, HBCommands.protArmor(Items.NETHERITE_HELMET, reg));
        setItemSlot(EquipmentSlot.CHEST, HBCommands.protArmor(Items.NETHERITE_CHESTPLATE, reg));
        setItemSlot(EquipmentSlot.LEGS, HBCommands.protArmor(Items.NETHERITE_LEGGINGS, reg));
        setItemSlot(EquipmentSlot.FEET, HBCommands.protArmor(Items.NETHERITE_BOOTS, reg));
        setItemSlot(EquipmentSlot.OFFHAND, HBCommands.godItem(Items.SHIELD, 1, reg));

        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
            setDropChance(slot, 0F);
        }
    }

    public ItemStack gear(Gear g) {
        if (arsenal.isEmpty()) buildArsenal();
        return arsenal.get(g);
    }

    private void buildArsenal() {
        var reg = level().registryAccess();
        arsenal.put(Gear.SWORD, HBCommands.godItem(Items.NETHERITE_SWORD, 1, reg));
        arsenal.put(Gear.AXE, HBCommands.godItem(Items.NETHERITE_AXE, 1, reg));
        arsenal.put(Gear.MACE, HBCommands.godItem(Items.MACE, 1, reg));
        arsenal.put(Gear.BOW, HBCommands.godItem(Items.BOW, 1, reg));
        arsenal.put(Gear.FLINT_AND_STEEL, new ItemStack(Items.FLINT_AND_STEEL));
        arsenal.put(Gear.CHESTPLATE, HBCommands.protArmor(Items.NETHERITE_CHESTPLATE, reg));
        arsenal.put(Gear.ELYTRA, new ItemStack(Items.ELYTRA));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));

        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this, Mob.class, 10, true, false,
                (entity, level) -> entity instanceof Enemy
                        && !(entity instanceof HerobrianEntity)
                        && ChaseController.onSurface(level, entity)));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);

        MobGrudge.provoke(level, this);

        for (UUID id : pacified) {
            if (level.getEntity(id) instanceof IronGolem g && g.getTarget() == this) g.setTarget(null);
        }

        if (getItemBySlot(EquipmentSlot.HEAD).isEmpty()) equipArmor();

        brain.tick(level);
        refreshBossBar();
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
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target != null && !(target instanceof Player) && !(target instanceof Enemy)) return;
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