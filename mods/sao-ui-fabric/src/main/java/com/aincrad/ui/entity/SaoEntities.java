package com.aincrad.ui.entity;

import com.aincrad.ui.SaoUiFabricMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class SaoEntities {
    private static final ResourceLocation ILLFANG_ID =
            ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "illfang_boss");
    private static final ResourceLocation DUMMY_ID =
            ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "target_dummy");

    public static final EntityType<IllfangBossEntity> ILLFANG_BOSS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ILLFANG_ID,
            EntityType.Builder.of(IllfangBossEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 3.0F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, ILLFANG_ID))
    );

    public static final EntityType<SaoDummyEntity> TARGET_DUMMY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            DUMMY_ID,
            EntityType.Builder.of(SaoDummyEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, DUMMY_ID))
    );

    private SaoEntities() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(ILLFANG_BOSS, IllfangBossEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TARGET_DUMMY, SaoDummyEntity.createAttributes());
    }
}
