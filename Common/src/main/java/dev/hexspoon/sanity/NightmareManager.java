package dev.hexspoon.sanity;

import dev.hexspoon.config.SanityServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 梦魇实体的生成与上限控制：心象（濒裂）与显形梦魇（更深裂隙）以及失神梦魇（失神时凝成）。
 * 心象不掉材料但拍散可回理智；另外两类可掉落妄思残质并回理智。
 */
public final class NightmareManager {
    private NightmareManager() {}

    public static void spawnHeart(ServerLevel level, ServerPlayer owner) {
        if (countOwned(level, owner, SanityNightmareEntity.KIND_HEART) >= 1) {
            return;
        }
        Vec3 pos = findSpawnPos(level, owner, 10.0, 16.0);
        if (pos == null) {
            return;
        }
        spawn(level, owner, pos, SanityNightmareEntity.KIND_HEART, 25 * 20, 2);
    }

    public static void spawnManifest(ServerLevel level, ServerPlayer owner) {
        if (countOwned(level, owner, SanityNightmareEntity.KIND_MANIFEST) >= 2) {
            return;
        }
        Vec3 pos = findSpawnPos(level, owner, 8.0, 14.0);
        if (pos == null) {
            return;
        }
        spawn(level, owner, pos, SanityNightmareEntity.KIND_MANIFEST, 60 * 20, 3);
    }

    public static void spawnBreachNightmares(ServerLevel level, ServerPlayer owner, SanityServerConfig cfg) {
        if (!cfg.getEnableNightmares()) {
            return;
        }
        int existing = countOwned(level, owner, SanityNightmareEntity.KIND_BREACH);
        int want = 1 + level.getRandom().nextInt(2);
        int toSpawn = Math.max(0, Math.min(2 - existing, want));
        int lifetime = 60 * 20 + (int) Math.round(cfg.getBreachLockSeconds() * 20.0);
        for (int i = 0; i < toSpawn; i++) {
            Vec3 pos = findSpawnPos(level, owner, 6.0, 12.0);
            if (pos == null) {
                continue;
            }
            spawn(level, owner, pos, SanityNightmareEntity.KIND_BREACH, lifetime, 3);
        }
    }

    private static int countOwned(ServerLevel level, ServerPlayer owner, int kind) {
        List<SanityNightmareEntity> list = level.getEntitiesOfClass(SanityNightmareEntity.class,
            owner.getBoundingBox().inflate(96.0),
            e -> e.getKind() == kind && e.isOwnedBy(owner.getUUID()));
        return list.size();
    }

    private static Vec3 findSpawnPos(ServerLevel level, ServerPlayer owner, double minDist, double maxDist) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
            double dist = minDist + level.getRandom().nextDouble() * (maxDist - minDist);
            double x = owner.getX() + Math.cos(angle) * dist;
            double z = owner.getZ() + Math.sin(angle) * dist;
            double y = owner.getY() + (level.getRandom().nextInt(5) - 2);
            BlockPos pos = BlockPos.containing(x, y, z);
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
        return null;
    }

    private static void spawn(ServerLevel level, ServerPlayer owner, Vec3 pos, int kind, int lifetimeTicks,
        int hitsRequired) {
        SanityNightmareEntity entity = dev.hexspoon.api.HexSpoonEntities.NIGHTMARE
            .create(level, EntitySpawnReason.COMMAND);
        if (entity == null) {
            return;
        }
        entity.configure(kind, owner.getUUID(), lifetimeTicks, hitsRequired);
        entity.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(entity);
    }
}
