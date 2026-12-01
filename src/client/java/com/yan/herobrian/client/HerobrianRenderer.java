package com.yan.herobrian.client;

import com.yan.herobrian.ai.AnimationController;
import com.yan.herobrian.entity.HerobrianEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

public class HerobrianRenderer
        extends HumanoidMobRenderer<HerobrianEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {

    private static final Identifier TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public HerobrianRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);

        ArmorModelSet<HumanoidModel<HumanoidRenderState>> armorModels =
                ArmorModelSet.bake(
                        ModelLayers.PLAYER_ARMOR,
                        context.getModelSet(),
                        HumanoidModel::new);

        this.addLayer(new HumanoidArmorLayer<>(this, armorModels, context.getEquipmentRenderer()));
    }

    @Override
    public @NonNull HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    public void extractRenderState(@NonNull HerobrianEntity entity, @NonNull HumanoidRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        int raw = entity.getEntityData().get(HerobrianEntity.ANIM_STATE);
        AnimationController.Anim[] values = AnimationController.Anim.values();
        if (raw < 0 || raw >= values.length) return;

        AnimationController.Anim anim = values[raw];
        if (anim == AnimationController.Anim.BOW_DRAW || anim == AnimationController.Anim.BOW_RELEASE) {
            state.rightArmPose = HumanoidModel.ArmPose.BOW_AND_ARROW;
        }
    }

    @Override
    public @NonNull Identifier getTextureLocation(@NonNull HumanoidRenderState state) {
        return TEXTURE;
    }
}