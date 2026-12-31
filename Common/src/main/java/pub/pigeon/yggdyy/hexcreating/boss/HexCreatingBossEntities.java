package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.function.BiConsumer;

/**
 * Boss 实体类型注册与属性。
 */
public final class HexCreatingBossEntities {
    public static final Identifier OVERTHINKING_ID =
        Identifier.fromNamespaceAndPath("hexcreating", "overthinking");
    public static final Identifier OVERTHINKING_PART_ID =
        Identifier.fromNamespaceAndPath("hexcreating", "overthinking_part");

    public static final EntityType<HexCreatingBoss> OVERTHINKING = EntityType.Builder
        .of(HexCreatingBoss::new, MobCategory.MONSTER)
        .sized(9.0f, 9.0f)
        .clientTrackingRange(8)
        .updateInterval(1)
        .build(ResourceKey.create(Registries.ENTITY_TYPE, OVERTHINKING_ID));

    public static final EntityType<HexCreatingBossPart> OVERTHINKING_PART = EntityType.Builder
        .of(HexCreatingBossPart::new, MobCategory.MISC)
        .sized(1.0f, 1.0f)
        .clientTrackingRange(8)
        .updateInterval(1)
        .build(ResourceKey.create(Registries.ENTITY_TYPE, OVERTHINKING_PART_ID));

    private HexCreatingBossEntities() {
    }

    public static void registerEntityTypes(BiConsumer<EntityType<?>, Identifier> r) {
        r.accept(OVERTHINKING, OVERTHINKING_ID);
        r.accept(OVERTHINKING_PART, OVERTHINKING_PART_ID);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 1200.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.ATTACK_DAMAGE, 0.0);
    }
}
