package pub.pigeon.yggdyy.hexcreating.boss;

import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.config.SanityServerConfig;
import dev.hexspoon.sanity.SanityManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Boss 阶段三领域：边界粒子、半径与领域内理智损耗。
 * 不复用 AreaField，避免被玩家领域长度裁决吞掉。
 */
public final class HexCreatingBossDomain {
    private static final int PARTICLE_COLOR = 0xB56BFF;
    private static final int BOUNDARY_SAMPLES = 24;

    private HexCreatingBossDomain() {
    }

    public static void emitBoundaryParticles(ServerLevel level, Vec3 center, double radius, boolean contracted) {
        double factor = contracted ? 0.85 : 1.0;
        for (int i = 0; i < BOUNDARY_SAMPLES; i++) {
            double theta = level.getRandom().nextDouble() * Math.PI * 2.0;
            double phi = Math.acos(2.0 * level.getRandom().nextDouble() - 1.0);
            double jitter = contracted ? 0.85 + level.getRandom().nextDouble() * 0.3 : 1.0;
            double r = radius * factor * jitter;
            double x = center.x + Math.sin(phi) * Math.cos(theta) * r;
            double y = center.y + Math.cos(phi) * r;
            double z = center.z + Math.sin(phi) * Math.sin(theta) * r;
            level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.4f),
                x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
            if (i % 3 == 0) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    public static void drainSanity(ServerLevel level, Vec3 center, double radius) {
        drainSanity(level, center, radius, 1.0);
    }

    public static void drainSanity(ServerLevel level, Vec3 center, double radius, double drainMultiplier) {
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        if (cfg == null || !cfg.getEnabled()) {
            return;
        }
        double perSecond = cfg.getEnemyDomainDrainPerSecond()
            * HexCreatingBossDifficulty.domainDrainMultiplier(level.getDifficulty())
            * Math.max(0.0, drainMultiplier);
        if (perSecond <= 0.0) {
            return;
        }
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                continue;
            }
            if (player.distanceToSqr(center) <= radiusSqr) {
                SanityManager.applyExternalDomainDrain(player, perSecond);
            }
        }
    }
}
