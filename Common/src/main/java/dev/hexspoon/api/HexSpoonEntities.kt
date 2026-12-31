package dev.hexspoon.api

import dev.hexspoon.HexSpoon
import dev.hexspoon.sanity.SanityNightmareEntity
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory

/**
 * HexSpoon 自有实体类型。双端入口各自把它注册到 ENTITY_TYPE 注册表。
 */
object HexSpoonEntities {
    @JvmField
    val NIGHTMARE: EntityType<SanityNightmareEntity> = run {
        val factory = EntityType.EntityFactory<SanityNightmareEntity> { type, level ->
            SanityNightmareEntity(type, level)
        }
        EntityType.Builder.of(factory, MobCategory.MISC)
            .sized(0.9f, 0.9f)
            .clientTrackingRange(10)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, HexSpoon.id("sanity_nightmare")))
    }
}
