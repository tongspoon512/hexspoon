package pub.pigeon.yggdyy.hexcreating.boss;

import dev.hexspoon.sanity.SanityManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Boss 的四种主动攻击与瞬态危险物：
 * <ul>
 *   <li>龙息地池（全阶段）：紫色预警圈后生成原版龙息云雾，走入每次 8 点伤害；</li>
 *   <li>撞地尖牙阵（阶段二）：Boss 撞地后以落点为中心、8 格范围内水波状扩散唤魔者尖牙；</li>
 *   <li>正弦波粒子射线（阶段二、三）：从巨眼射出的慢速摆动射线，命中 7 点伤害后消散；</li>
 *   <li>触手包抄（阶段三）：触手缠住玩家 5 秒，锁定移动、持续伤害并急剧流失理智，可被咒力打击打断。</li>
 * </ul>
 * 所有瞬态状态都不存档，读档 / 转阶段 / 死亡 / 移除时统一清理。
 */
public final class HexCreatingBossAttacks {
    private static final int PARTICLE_COLOR = 0xB56BFF;
    private static final int BREATH_TELEGRAPH_TICKS = 20;
    private static final int BREATH_DURATION_TICKS = 100;
    private static final double BREATH_RADIUS = 4.0;
    private static final double BREATH_DAMAGE = 8.0;
    private static final int BREATH_HIT_INTERVAL_TICKS = 10;

    private static final int SLAM_WINDUP_TICKS = 20;
    private static final int SLAM_RECOVER_TICKS = 30;
    private static final int SLAM_RISE_TICKS = 15;
    private static final double SLAM_RADIUS = 8.0;

    private static final int RAY_CHARGE_TICKS = 15;
    private static final double RAY_BASE_SPEED = 0.25;
    private static final double RAY_MAX_LENGTH = 48.0;
    private static final double RAY_AMPLITUDE = 1.5;
    private static final double RAY_WAVELENGTH = 4.0;
    private static final double RAY_DAMAGE = 7.0;
    private static final double RAY_HIT_INFLATE = 0.9;

    private static final int GRAB_TELEGRAPH_TICKS = 20;
    private static final int GRAB_DURATION_TICKS = 100;
    private static final double GRAB_RANGE = 14.0;
    private static final double GRAB_DAMAGE = 2.0;
    private static final double GRAB_HIT_INTERVAL_TICKS = 20.0;

    private static final double[] TENTACLE_BASE_ANGLES = {20.0, 80.0, 140.0, -160.0, -100.0, -40.0};

    private static final DustParticleOptions DUST_OUTER = new DustParticleOptions(0xC77DFF, 1.8f);
    private static final DustParticleOptions DUST_CORE = new DustParticleOptions(0xF6D9FF, 1.2f);
    private static final DustParticleOptions DUST_WARN = new DustParticleOptions(0xE06666, 1.2f);
    private static final DustParticleOptions DUST_PURPLE = new DustParticleOptions(PARTICLE_COLOR, 1.4f);

    private static final class BreathPool {
        final Vec3 center;
        final Map<Integer, Long> nextHit = new HashMap<>();
        int age = 0;
        AreaEffectCloud cloud;

        BreathPool(Vec3 center) {
            this.center = center;
        }
    }

    private static final class SineRay {
        Vec3 origin;
        Vec3 dir;
        Vec3 perp;
        UUID targetId;
        int chargeTicks = RAY_CHARGE_TICKS;
        double traveled = 0.0;
        boolean fired = false;
        int age = 0;
    }

    private final List<BreathPool> pools = new ArrayList<>();
    private final List<SineRay> rays = new ArrayList<>();

    // 撞地尖牙阵状态：0 无 / 1 蓄力 / 2 落地硬直 / 3 起身
    private int slamPhase = 0;
    private int slamTimer = 0;
    private double slamGroundY = 0.0;
    private double slamStartY = 0.0;
    private double slamHoverY = 0.0;

    // 触手包抄状态：0 无 / 1 蓄力 / 2 抓取中
    private int grabPhase = 0;
    private int grabTimer = 0;
    private UUID grabPlayer = null;
    private Vec3 grabAnchor = Vec3.ZERO;
    private int grabTentacle = 0;

    public boolean isSlamActive() {
        return slamPhase != 0;
    }

    public boolean isGrabbing() {
        return grabPhase == 2;
    }

    public boolean isGrabActive() {
        return grabPhase != 0;
    }

    public boolean hasRayCharging() {
        for (SineRay ray : rays) {
            if (!ray.fired) {
                return true;
            }
        }
        return false;
    }

    // ===== 龙息地池 =====

    public boolean startBreathPool(HexCreatingBoss boss, ServerLevel level, ServerPlayer target) {
        double groundY = findGroundY(level, target.getX(), target.getY(), target.getZ(), 12);
        if (Double.isNaN(groundY)) {
            return false;
        }
        Vec3 center = new Vec3(target.getX(), groundY + 0.1, target.getZ());
        pools.add(new BreathPool(center));
        level.playSound(null, center.x, center.y, center.z,
            SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.2f, 0.6f);
        return true;
    }

    private void tickBreathPools(HexCreatingBoss boss, ServerLevel level, long now) {
        if (pools.isEmpty()) {
            return;
        }
        double damage = BREATH_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty());
        Iterator<BreathPool> it = pools.iterator();
        while (it.hasNext()) {
            BreathPool pool = it.next();
            pool.age++;
            if (pool.age <= BREATH_TELEGRAPH_TICKS) {
                // 预警圈
                if ((pool.age & 1) == 0) {
                    for (int i = 0; i < 16; i++) {
                        double angle = Math.PI * 2.0 * i / 16.0;
                        double x = pool.center.x + Math.cos(angle) * BREATH_RADIUS;
                        double z = pool.center.z + Math.sin(angle) * BREATH_RADIUS;
                        level.sendParticles(DUST_PURPLE, x, pool.center.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
                        if (i % 4 == 0) {
                            level.sendParticles(ParticleTypes.END_ROD, x, pool.center.y + 0.2, z,
                                1, 0.0, 0.0, 0.0, 0.0);
                        }
                    }
                }
                if (pool.age == BREATH_TELEGRAPH_TICKS) {
                    spawnBreathCloud(level, pool);
                }
                continue;
            }
            // 生效阶段：按玩家命中冷却结算 8 点伤害
            for (ServerPlayer player : level.players()) {
                if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                    continue;
                }
                double dx = player.getX() - pool.center.x;
                double dz = player.getZ() - pool.center.z;
                if (dx * dx + dz * dz > BREATH_RADIUS * BREATH_RADIUS) {
                    continue;
                }
                if (Math.abs(player.getY() - pool.center.y) > 2.0) {
                    continue;
                }
                long next = pool.nextHit.getOrDefault(player.getId(), 0L);
                if (now < next) {
                    continue;
                }
                pool.nextHit.put(player.getId(), now + BREATH_HIT_INTERVAL_TICKS);
                player.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
                level.sendParticles(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f),
                    player.getX(), player.getY() + 1.0, player.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.8f, 0.9f);
            }
            if ((pool.age % 5) == 0) {
                for (int i = 0; i < 12; i++) {
                    double angle = Math.PI * 2.0 * i / 12.0;
                    double x = pool.center.x + Math.cos(angle) * BREATH_RADIUS;
                    double z = pool.center.z + Math.sin(angle) * BREATH_RADIUS;
                    level.sendParticles(DUST_PURPLE, x, pool.center.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            if (pool.age >= BREATH_TELEGRAPH_TICKS + BREATH_DURATION_TICKS) {
                discardCloud(pool);
                it.remove();
            }
        }
    }

    private static void spawnBreathCloud(ServerLevel level, BreathPool pool) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, pool.center.x, pool.center.y, pool.center.z);
        cloud.setOwner(null);
        cloud.setRadius((float) BREATH_RADIUS);
        cloud.setDuration(BREATH_DURATION_TICKS);
        cloud.setCustomParticle(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0f));
        cloud.setPotionContents(PotionContents.EMPTY);
        cloud.setWaitTime(0);
        level.addFreshEntity(cloud);
        pool.cloud = cloud;
    }

    private static void discardCloud(BreathPool pool) {
        if (pool.cloud != null && pool.cloud.isAlive()) {
            pool.cloud.discard();
        }
        pool.cloud = null;
    }

    // ===== 撞地尖牙阵 =====

    public boolean startSlam(HexCreatingBoss boss, ServerLevel level) {
        double groundY = findGroundY(level, boss.getX(), boss.getY(), boss.getZ(), 16);
        if (Double.isNaN(groundY)) {
            return false;
        }
        slamGroundY = groundY;
        slamPhase = 1;
        slamTimer = SLAM_WINDUP_TICKS;
        boss.broadcast(level, Component.translatable("hexcreating.boss.phase2.slam"));
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
            SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0f, 0.7f);
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
            SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 2.0f, 0.6f);
        return true;
    }

    private void tickSlam(HexCreatingBoss boss, ServerLevel level, long now) {
        if (slamPhase == 0) {
            return;
        }
        switch (slamPhase) {
            case 1 -> {
                // 蓄力：紫色粒子向脚下收敛
                if ((slamTimer & 1) == 0) {
                    for (int i = 0; i < 10; i++) {
                        double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
                        double r = 2.0 + level.getRandom().nextDouble() * 3.0;
                        double x = boss.getX() + Math.cos(angle) * r;
                        double z = boss.getZ() + Math.sin(angle) * r;
                        level.sendParticles(DUST_PURPLE, x, slamGroundY + 0.2, z, 1, 0.0, 0.2, 0.0, 0.02);
                    }
                }
                if (--slamTimer <= 0) {
                    slamPhase = 2;
                    slamTimer = SLAM_RECOVER_TICKS;
                    boss.setPos(boss.getX(), slamGroundY + 2.0, boss.getZ());
                    level.playSound(null, boss.getX(), slamGroundY, boss.getZ(),
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.7f);
                    level.sendParticles(DUST_OUTER, boss.getX(), slamGroundY + 0.5, boss.getZ(),
                        80, 3.0, 0.5, 3.0, 0.15);
                    level.sendParticles(ParticleTypes.SCULK_SOUL, boss.getX(), slamGroundY + 0.5, boss.getZ(),
                        40, 3.0, 0.4, 3.0, 0.05);
                    spawnFangWave(boss, level, boss.getX(), slamGroundY, boss.getZ());
                }
            }
            case 2 -> {
                if (--slamTimer <= 0) {
                    slamPhase = 3;
                    slamTimer = SLAM_RISE_TICKS;
                    slamStartY = boss.getY();
                    slamHoverY = boss.hoverBaseY(now);
                }
            }
            case 3 -> {
                double t = 1.0 - Math.max(0, slamTimer - 1) / (double) SLAM_RISE_TICKS;
                t = Mth.clamp(t, 0.0, 1.0);
                boss.setPos(boss.getX(), slamStartY + (slamHoverY - slamStartY) * t, boss.getZ());
                if (--slamTimer <= 0) {
                    slamPhase = 0;
                }
            }
            default -> slamPhase = 0;
        }
    }

    private void spawnFangWave(HexCreatingBoss boss, ServerLevel level, double cx, double groundY, double cz) {
        for (int ring = 1; ring <= (int) SLAM_RADIUS; ring++) {
            double offset = (ring % 2 == 0) ? Math.PI / 8.0 : 0.0;
            for (int k = 0; k < 8; k++) {
                double angle = offset + k * Math.PI * 2.0 / 8.0;
                double x = cx + Math.cos(angle) * ring;
                double z = cz + Math.sin(angle) * ring;
                double y = findGroundY(level, x, groundY + 2.0, z, 4);
                if (Double.isNaN(y)) {
                    continue;
                }
                float yaw = (float) (Math.toDegrees(angle) + 90.0);
                EvokerFangs fangs = new EvokerFangs(level, x, y, z, yaw, 4 + ring * 4, boss);
                level.addFreshEntity(fangs);
            }
        }
        level.playSound(null, cx, groundY, cz,
            SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.6f, 0.8f);
    }

    // ===== 正弦波粒子射线 =====

    public boolean startRay(HexCreatingBoss boss, ServerLevel level, ServerPlayer target) {
        if (target == null) {
            return false;
        }
        SineRay ray = new SineRay();
        ray.targetId = target.getUUID();
        rays.add(ray);
        Vec3 eye = boss.getVisuals().getEyeWorldPos(boss);
        level.sendParticles(DUST_OUTER, eye.x, eye.y, eye.z, 24, 0.4, 0.4, 0.4, 0.08);
        level.playSound(null, eye.x, eye.y, eye.z,
            SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.5f, 0.8f);
        return true;
    }

    private void tickRays(HexCreatingBoss boss, ServerLevel level, long now) {
        if (rays.isEmpty()) {
            return;
        }
        double speed = RAY_BASE_SPEED * HexCreatingBossDifficulty.raySpeedMultiplier(level.getDifficulty());
        double damage = RAY_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty());
        Iterator<SineRay> it = rays.iterator();
        while (it.hasNext()) {
            SineRay ray = it.next();
            ray.age++;
            if (!ray.fired) {
                // 蓄力：巨眼处聚拢粒子
                if ((ray.chargeTicks & 1) == 0) {
                    Vec3 eye = boss.getVisuals().getEyeWorldPos(boss);
                    level.sendParticles(DUST_PURPLE, eye.x, eye.y, eye.z, 6, 0.5, 0.5, 0.5, 0.05);
                }
                if (--ray.chargeTicks > 0) {
                    continue;
                }
                ServerPlayer target = level.getServer() == null ? null
                    : level.getServer().getPlayerList().getPlayer(ray.targetId);
                Vec3 origin = boss.getVisuals().getEyeWorldPos(boss);
                if (target == null || !target.isAlive() || target.level() != level
                    || target.isSpectator() || target.distanceToSqr(boss) > 64.0 * 64.0) {
                    it.remove();
                    continue;
                }
                Vec3 dir = target.getEyePosition().subtract(origin);
                if (dir.lengthSqr() < 1e-4) {
                    it.remove();
                    continue;
                }
                dir = dir.normalize();
                Vec3 perp = dir.cross(new Vec3(0.0, 1.0, 0.0));
                if (perp.lengthSqr() < 1e-4) {
                    perp = new Vec3(1.0, 0.0, 0.0);
                } else {
                    perp = perp.normalize();
                }
                ray.origin = origin;
                ray.dir = dir;
                ray.perp = perp;
                ray.fired = true;
                level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 1.4f, 1.2f);
                continue;
            }
            // 已发射：按 0.05 格分段推进
            double remaining = speed;
            boolean finished = false;
            Vec3 last = rayPoint(ray, ray.traveled);
            while (remaining > 0.0 && ray.traveled < RAY_MAX_LENGTH) {
                double step = Math.min(0.05, remaining);
                double nextT = Math.min(RAY_MAX_LENGTH, ray.traveled + step);
                Vec3 point = rayPoint(ray, nextT);
                emitRayTrail(level, last, point, now);
                last = point;
                ray.traveled = nextT;
                remaining -= step;
                if (isSolid(level, point)) {
                    rayImpact(level, point);
                    finished = true;
                    break;
                }
                ServerPlayer hit = null;
                for (ServerPlayer player : level.players()) {
                    if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                        continue;
                    }
                    AABB box = player.getBoundingBox().inflate(RAY_HIT_INFLATE);
                    if (box.contains(point)) {
                        hit = player;
                        break;
                    }
                }
                if (hit != null) {
                    hit.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
                    rayImpact(level, point);
                    finished = true;
                    break;
                }
                if (ray.traveled >= RAY_MAX_LENGTH) {
                    rayImpact(level, point);
                    finished = true;
                    break;
                }
            }
            if (finished) {
                it.remove();
            }
        }
    }

    private static Vec3 rayPoint(SineRay ray, double t) {
        double offset = Math.sin(t / RAY_WAVELENGTH * Math.PI * 2.0) * RAY_AMPLITUDE;
        return ray.origin.add(ray.dir.scale(t)).add(ray.perp.scale(offset));
    }

    private static void emitRayTrail(ServerLevel level, Vec3 from, Vec3 to, long now) {
        level.sendParticles(DUST_OUTER, to.x, to.y, to.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(DUST_CORE, to.x, to.y, to.z, 1, 0.0, 0.0, 0.0, 0.0);
        if ((now % 3L) == 0L) {
            level.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 1, 0.05, 0.05, 0.05, 0.02);
        }
    }

    private static void rayImpact(ServerLevel level, Vec3 pos) {
        level.sendParticles(DUST_OUTER, pos.x, pos.y, pos.z, 30, 0.5, 0.5, 0.5, 0.12);
        level.sendParticles(DUST_CORE, pos.x, pos.y, pos.z, 16, 0.3, 0.3, 0.3, 0.08);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 12, 0.4, 0.4, 0.4, 0.1);
        level.playSound(null, pos.x, pos.y, pos.z,
            SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.4f, 0.8f);
    }

    // ===== 触手包抄 =====

    public boolean startGrab(HexCreatingBoss boss, ServerLevel level, ServerPlayer target) {
        if (target == null || target.distanceToSqr(boss) > GRAB_RANGE * GRAB_RANGE) {
            return false;
        }
        grabPhase = 1;
        grabTimer = GRAB_TELEGRAPH_TICKS;
        grabPlayer = target.getUUID();
        grabAnchor = target.position();
        grabTentacle = chooseTentacle(boss, target);
        boss.broadcast(level, Component.translatable("hexcreating.boss.phase3.grab_warn"));
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
            SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.4f, 0.9f);
        return true;
    }

    private static int chooseTentacle(HexCreatingBoss boss, ServerPlayer target) {
        Vec3 local = rotate(new Quaternionf()
                .rotationY((float) Math.toRadians(boss.getYRot())).conjugate(),
            target.position().subtract(boss.position()));
        double angle = Math.toDegrees(Math.atan2(local.z, local.x));
        int best = 0;
        double bestDiff = Double.MAX_VALUE;
        for (int i = 0; i < TENTACLE_BASE_ANGLES.length; i++) {
            double diff = Math.abs(Mth.wrapDegrees((float) (angle - TENTACLE_BASE_ANGLES[i])));
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return best;
    }

    private void tickGrab(HexCreatingBoss boss, ServerLevel level, long now) {
        if (grabPhase == 0 || grabPlayer == null) {
            return;
        }
        ServerPlayer player = level.getServer() == null ? null
            : level.getServer().getPlayerList().getPlayer(grabPlayer);
        if (player == null || !player.isAlive() || player.isSpectator() || player.isCreative()
            || player.level() != level) {
            releaseGrab(level, false);
            return;
        }
        Vec3 playerPos = player.position();
        if (grabPhase == 1) {
            if (playerPos.distanceToSqr(boss.position()) > GRAB_RANGE * GRAB_RANGE) {
                releaseGrab(level, false);
                return;
            }
            boss.getVisuals().setLash(boss, grabTentacle, playerPos.add(0.0, 1.0, 0.0), now, 4);
            if ((grabTimer & 1) == 0) {
                Vec3 from = boss.getVisuals().getTentacleTipWorldPos(boss, grabTentacle);
                drawParticleLine(level, from, playerPos.add(0.0, 1.0, 0.0), DUST_WARN);
            }
            if (--grabTimer <= 0) {
                grabPhase = 2;
                grabTimer = GRAB_DURATION_TICKS;
                grabAnchor = playerPos;
                boss.broadcast(level, Component.translatable("hexcreating.boss.phase3.grab"));
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.6f, 0.8f);
            }
            return;
        }
        // 抓取中
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(grabAnchor.x, grabAnchor.y, grabAnchor.z);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 255, false, false, false));
        boss.getVisuals().setLash(boss, grabTentacle, playerPos.add(0.0, 1.0, 0.0), now, 4);
        Vec3 wrap = playerPos.add(0.0, 1.0, 0.0);
        level.sendParticles(DUST_PURPLE, wrap.x, wrap.y, wrap.z, 6, 0.5, 0.6, 0.5, 0.02);
        level.sendParticles(ParticleTypes.SCULK_SOUL, wrap.x, wrap.y, wrap.z, 2, 0.4, 0.5, 0.4, 0.02);
        if ((grabTimer % 2) == 0) {
            Vec3 from = boss.getVisuals().getTentacleTipWorldPos(boss, grabTentacle);
            drawParticleLine(level, from, wrap, DUST_PURPLE);
        }
        if ((grabTimer % (int) GRAB_HIT_INTERVAL_TICKS) == 0) {
            double damage = GRAB_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty());
            player.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
            SanityManager.applyExternalDomainDrain(player, HexCreatingBossDifficulty.grabSanityPerSecond(level.getDifficulty()));
        }
        if (--grabTimer <= 0) {
            releaseGrab(level, false);
        }
    }

    /** 释放/打断触手包抄；brokenByBossHurt 为真时广播挣脱提示。 */
    public void releaseGrab(ServerLevel level, boolean brokenByBossHurt) {
        if (grabPhase == 0 && grabPlayer == null) {
            return;
        }
        boolean wasGrabbing = grabPhase == 2;
        grabPhase = 0;
        grabTimer = 0;
        grabPlayer = null;
        grabAnchor = Vec3.ZERO;
        if (brokenByBossHurt && wasGrabbing && level != null) {
            broadcastNearby(level, Component.translatable("hexcreating.boss.phase3.grab_release"));
        }
    }

    private void broadcastNearby(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.level() == level) {
                player.sendOverlayMessage(message);
            }
        }
    }

    private static void drawParticleLine(ServerLevel level, Vec3 from, Vec3 to, DustParticleOptions dust) {
        double dist = from.distanceTo(to);
        if (dist < 1e-3) {
            return;
        }
        int steps = Math.max(1, (int) Math.ceil(dist / 0.5));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // ===== 主循环与清理 =====

    public void tickAll(HexCreatingBoss boss, ServerLevel level, long now) {
        tickBreathPools(boss, level, now);
        tickSlam(boss, level, now);
        tickRays(boss, level, now);
        tickGrab(boss, level, now);
    }

    /** 清理全部瞬态危险物与抓取（转阶段 / 死亡 / 移除 / 读档时调用）。 */
    public void clearAll(ServerLevel level, HexCreatingBoss boss) {
        for (BreathPool pool : pools) {
            discardCloud(pool);
        }
        pools.clear();
        rays.clear();
        slamPhase = 0;
        slamTimer = 0;
        if (boss != null) {
            boss.getVisuals().clearLash();
        }
        if (grabPhase != 0 || grabPlayer != null) {
            grabPhase = 0;
            grabTimer = 0;
            grabPlayer = null;
            grabAnchor = Vec3.ZERO;
        }
    }

    public boolean hasHazards() {
        return !pools.isEmpty() || !rays.isEmpty() || slamPhase != 0 || grabPhase != 0;
    }

    // ===== 辅助 =====

    private static boolean isSolid(ServerLevel level, Vec3 point) {
        BlockPos pos = BlockPos.containing(point);
        if (!level.isInWorldBounds(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.isSolid();
    }

    private static double findGroundY(ServerLevel level, double x, double y, double z, int maxDown) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 2, Mth.floor(z));
        for (int i = 0; i <= maxDown + 2; i++) {
            if (!level.isInWorldBounds(pos)) {
                return Double.NaN;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.isSolid()) {
                BlockState above = level.getBlockState(pos.above());
                if (above.isAir() || above.getFluidState().isEmpty() && !above.isSolid()) {
                    return pos.getY() + 1.0;
                }
            }
            pos.move(0, -1, 0);
        }
        return Double.NaN;
    }

    private static Vec3 rotate(Quaternionf q, Vec3 v) {
        Vector3f vec = new Vector3f((float) v.x, (float) v.y, (float) v.z);
        vec.rotate(q);
        return new Vec3(vec.x, vec.y, vec.z);
    }
}
