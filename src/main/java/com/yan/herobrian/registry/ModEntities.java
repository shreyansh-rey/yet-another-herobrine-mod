package com.yan.herobrian.registry;

import com.yan.herobrian.HerobrianMod;
import com.yan.herobrian.entity.HerobrianEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {

    public static final ResourceKey<EntityType<?>> HEROBRIAN_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(HerobrianMod.MOD_ID, "herobrian"));

    public static final EntityType<HerobrianEntity> HEROBRIAN = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            HEROBRIAN_KEY,
            EntityType.Builder.of(HerobrianEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(HEROBRIAN_KEY));

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(HEROBRIAN, HerobrianEntity.createAttributes());
    }
}
