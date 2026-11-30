package com.yan.herobrian.ai;

import com.yan.herobrian.entity.HerobrianEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

public final class AnimationController {

    public enum Anim { IDLE, MELEE, BOW_DRAW, BOW_RELEASE, WATER }

    public static final int MELEE_TICKS = 6;      // vanilla swing length
    public static final int RELEASE_TICKS = 10;   // pause after loose, like skeleton

    private final HerobrianEntity self;
    private Anim state = Anim.IDLE;
    private int stateTicks;
    private int drawTicks;

    public AnimationController(HerobrianEntity self) {
        this.self = self;
    }

    public Anim state() {
        return state;
    }

    public void tick() {
        if ((state == Anim.MELEE || state == Anim.BOW_RELEASE) && --stateTicks <= 0) {
            setState(Anim.IDLE);
        }
    }

    public void playMelee() {
        self.swing(InteractionHand.MAIN_HAND);
        stateTicks = MELEE_TICKS;
        setState(Anim.MELEE);
    }

    public void beginDraw() {
        if (state == Anim.BOW_DRAW || state == Anim.BOW_RELEASE) return;
        if (!self.getMainHandItem().is(Items.BOW)) return;
        stopHand(InteractionHand.OFF_HAND);
        if (!self.isUsingItem()) self.startUsingItem(InteractionHand.MAIN_HAND);
        drawTicks = 0;
        setState(Anim.BOW_DRAW);
    }

    public boolean tickDraw(int fullTicks) {
        if (state != Anim.BOW_DRAW) return false;
        return ++drawTicks >= fullTicks;
    }

    public void release() {
        drawTicks = 0;
        stopHand(InteractionHand.MAIN_HAND);
        stateTicks = RELEASE_TICKS;
        setState(Anim.BOW_RELEASE);
    }

    public void endDraw() {
        if (state != Anim.BOW_DRAW) return;
        drawTicks = 0;
        stopHand(InteractionHand.MAIN_HAND);
        setState(Anim.IDLE);
    }

    public void setGuard(boolean on) {
        if (!on) {
            stopHand(InteractionHand.OFF_HAND);
            return;
        }
        if (self.isUsingItem()) return;
        if (!self.getOffhandItem().is(Items.SHIELD)) return;
        self.startUsingItem(InteractionHand.OFF_HAND);
    }

    public void playWater() {
        setState(Anim.WATER);
    }

    public void setIdle() {
        setState(Anim.IDLE);
    }

    private void stopHand(InteractionHand hand) {
        if (self.isUsingItem() && self.getUsedItemHand() == hand) {
            self.stopUsingItem();
        }
    }

    private void setState(Anim next) {
        if (state == next) return;
        state = next;
        self.getEntityData().set(HerobrianEntity.ANIM_STATE, next.ordinal());
    }
}