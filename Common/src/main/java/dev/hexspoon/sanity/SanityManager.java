package dev.hexspoon.sanity;

import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell;
import at.petrak.hexcasting.api.misc.MediaConstants;
import dev.hexspoon.curse.CurseStrikeManager;
import at.petrak.hexcasting.common.casting.actions.spells.domain.AreaField;
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField;
import at.petrak.hexcasting.common.lib.HexItems;
import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.api.HexSpoonNetworking;
import dev.hexspoon.attributes.HexSpoonAttributes;
import dev.hexspoon.config.SanityServerConfig;
import dev.hexspoon.network.MsgClairvoyanceS2C;
import dev.hexspoon.network.MsgSanitySyncS2C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 理智值系统服务端权威逻辑。
 * <p>
 * 所有数值与开关均实时读取服务端配置 {@code HexSpoonConfig.server().sanity()}；
 * 玩家数据通过 {@link SanityStore} 存取（每个玩家单独保存）。
 */
public final class SanityManager {
    private SanityManager() {}

    public static final int STAGE_CLEAR = 0;
    public static final int STAGE_SHAKEN = 1;
    public static final int STAGE_FRACTURED = 2;

    private static final double EPS = 1e-6;
    private static final double CLEAR_FRACTION = 0.70;
    private static final double FRACTURED_FRACTION = 0.40;
    private static final long FRACTURE_BANNER_COOLDOWN_TICKS = 60L * 20L;
    /** 当前理智写入属性时的量化步长与同步间隔（tick）。 */
    private static final double SANITY_SYNC_STEP = 0.1;
    private static final long SANITY_SYNC_INTERVAL_TICKS = 5L;

    private static final class SentSnapshot {
        double sanity;
        int stage;
        long tick;

        SentSnapshot(double sanity, int stage, long tick) {
            this.sanity = sanity;
            this.stage = stage;
            this.tick = tick;
        }
    }

    // ===== 临时内存状态（UUID -> ...），在玩家退出/服务器停止时清理 =====
    private static final Map<UUID, Float> lastHealth = new HashMap<>();
    private static final Map<UUID, Boolean> sleeping = new HashMap<>();
    private static final Map<UUID, Double> mishapTokens = new HashMap<>();
    private static final Map<UUID, Long> mishapTokenTick = new HashMap<>();
    private static final Map<UUID, Long> domainExitGraceUntil = new HashMap<>();
    private static final Map<UUID, Boolean> inEnemyDomain = new HashMap<>();
    private static final Map<UUID, Boolean> inCrystalAura = new HashMap<>();
    private static final Map<UUID, Long> calmCooldownUntil = new HashMap<>();
    private static final Map<UUID, Long> calmMsgThrottleUntil = new HashMap<>();
    private static final Map<UUID, Long> breachGraceUntil = new HashMap<>();
    private static final Map<UUID, Long> fractureBannerCooldownUntil = new HashMap<>();
    private static final Map<UUID, Integer> stageState = new HashMap<>();
    private static final Map<UUID, Long> voidInSince = new HashMap<>();
    private static final Map<UUID, Integer> voidWhisperStage = new HashMap<>();
    private static final Map<UUID, Long> dispelWindowStart = new HashMap<>();
    private static final Map<UUID, Double> dispelWindowAccum = new HashMap<>();
    private static final Map<UUID, SentSnapshot> sent = new HashMap<>();
    private static final Map<UUID, Boolean> enabledSent = new HashMap<>();
    // ===== 属性同步缓冲：服务端保留精确值，按 0.1 量化、每 5 tick 写入 hexspoon:sanity =====
    private static final Map<UUID, Double> sanityBuffer = new HashMap<>();
    private static final Map<UUID, Double> lastWrittenBase = new HashMap<>();
    private static final Map<UUID, Double> lastModifierOffset = new HashMap<>();
    // ===== 二期临时内存状态 =====
    private static final Map<UUID, Long> clairvoyanceUntil = new HashMap<>();
    private static final Map<UUID, Long> shieldUntil = new HashMap<>();
    private static final Map<UUID, Long> vulnerabilityUntil = new HashMap<>();
    private static final Map<UUID, Long> calmingRegenUntil = new HashMap<>();
    private static final Map<UUID, Long> psychicResilienceUntil = new HashMap<>();
    private static final Map<UUID, Long> nextNightmareAt = new HashMap<>();
    // ===== 三期：燃思、护盾耐久与梦魇回理智防刷 =====
    private static final Map<UUID, Long> burnUntil = new HashMap<>();
    private static final Map<UUID, Double> shieldDurability = new HashMap<>();
    private static final Map<UUID, Double> shieldMaxDurability = new HashMap<>();
    private static final Map<UUID, Long> nightmareRestoreWindowStart = new HashMap<>();
    private static final Map<UUID, Double> nightmareRestoreAccum = new HashMap<>();

    private static final Identifier TRUTH_ATTUNEMENT_ID =
        Identifier.fromNamespaceAndPath("hexspoon", "truth_attunement");
    private static final DustParticleOptions SHIELD_RING_NORMAL = new DustParticleOptions(0x7FE8FF, 0.8f);
    private static final DustParticleOptions SHIELD_RING_LOW = new DustParticleOptions(0xC47DFF, 0.9f);

    private static SanityServerConfig cfg() {
        SanityServerConfig c = HexSpoonConfig.server().sanity();
        return c != null ? c : new SanityServerConfig();
    }

    private static long now(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            return 0L;
        }
        return server.overworld().getGameTime();
    }

    private static long now(ServerPlayer player) {
        return now(player.level());
    }

    private static boolean creativeExempt(ServerPlayer player, SanityServerConfig cfg) {
        return !cfg.getSanityAffectsCreative() && (player.isCreative() || player.isSpectator());
    }

    private static double clamp(double v, double min, double max) {
        if (!Double.isFinite(v)) {
            return min;
        }
        return Math.max(min, Math.min(max, v));
    }

    // ===== 玩家数据读写（数值保存在原版属性 hexspoon:sanity / hexspoon:sanity_max） =====

    private static AttributeInstance sanityInstance(ServerPlayer player) {
        return player.getAttribute(HexSpoonAttributes.holder(HexSpoonAttributes.SANITY));
    }

    private static AttributeInstance maxSanityInstance(ServerPlayer player) {
        return player.getAttribute(HexSpoonAttributes.holder(HexSpoonAttributes.SANITY_MAX));
    }

    /** 玩家当前的有效理智上限（配置基础值 + 属性修饰符）。 */
    public static double getMaxSanity(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        AttributeInstance inst = maxSanityInstance(player);
        double v = inst != null ? inst.getValue() : cfg.getMaxValue();
        if (!Double.isFinite(v) || v < 1.0) {
            v = cfg.getMaxValue();
        }
        return clamp(v, 1.0, 10000.0);
    }

    private static double modifierOffset(AttributeInstance inst) {
        return inst.getValue() - inst.getBaseValue();
    }

    /** 阈值随有效上限等比例缩放：配置值对应配置上限，修饰符改变上限后按同比例换算。 */
    private static double scaleThreshold(double configValue, SanityServerConfig cfg, double effectiveMax) {
        double base = cfg.getMaxValue();
        if (!Double.isFinite(base) || base <= 0.0) {
            return configValue;
        }
        return configValue * (effectiveMax / base);
    }

    public static double getSanity(ServerPlayer player) {
        double max = getMaxSanity(player);
        Double buffered = sanityBuffer.get(player.getUUID());
        if (buffered != null) {
            return clamp(buffered, 0.0, max);
        }
        AttributeInstance inst = sanityInstance(player);
        if (inst == null) {
            return max;
        }
        return clamp(inst.getValue(), 0.0, max);
    }

    public static void setSanity(ServerPlayer player, double value) {
        double max = getMaxSanity(player);
        double clamped = clamp(value, 0.0, max);
        UUID id = player.getUUID();
        if (!sanityBuffer.containsKey(id)) {
            AttributeInstance inst = sanityInstance(player);
            if (inst != null) {
                lastWrittenBase.put(id, inst.getBaseValue());
                lastModifierOffset.put(id, modifierOffset(inst));
            }
        }
        sanityBuffer.put(id, clamped);
    }

    private static void initSanityBuffer(ServerPlayer player) {
        UUID id = player.getUUID();
        double max = getMaxSanity(player);
        AttributeInstance inst = sanityInstance(player);
        double value;
        if (inst != null) {
            value = clamp(inst.getValue(), 0.0, max);
            lastWrittenBase.put(id, inst.getBaseValue());
            lastModifierOffset.put(id, modifierOffset(inst));
        } else {
            value = max;
        }
        sanityBuffer.put(id, value);
    }

    /**
     * 把内存中的精确理智按 0.1 量化写入属性（默认每 5 tick，force 时立即）。
     * 同时处理：属性 base 被命令/其他模组直接改写、修饰符变化、上限降低后的夹紧。
     */
    private static void flushSanityAttribute(ServerPlayer player, long now, boolean force) {
        UUID id = player.getUUID();
        AttributeInstance inst = sanityInstance(player);
        if (inst == null) {
            return;
        }
        double max = getMaxSanity(player);
        double offset = modifierOffset(inst);
        Double bufferedObj = sanityBuffer.get(id);
        Double lastBase = lastWrittenBase.get(id);
        Double lastOffset = lastModifierOffset.get(id);
        double buffered;
        if (bufferedObj == null) {
            buffered = clamp(inst.getValue(), 0.0, max);
            sanityBuffer.put(id, buffered);
            lastWrittenBase.put(id, inst.getBaseValue());
            lastModifierOffset.put(id, offset);
        } else {
            buffered = bufferedObj;
        }
        if (lastBase != null && Math.abs(inst.getBaseValue() - lastBase) > 1e-6) {
            // 外部直接改了 base（如 /attribute）：以属性当前值为准
            buffered = clamp(inst.getValue(), 0.0, max);
            sanityBuffer.put(id, buffered);
            lastWrittenBase.put(id, inst.getBaseValue());
            lastModifierOffset.put(id, offset);
        } else if (lastOffset != null && Math.abs(offset - lastOffset) > 1e-6) {
            // 修饰符变化：当前理智随偏移同步增减
            buffered = clamp(buffered + (offset - lastOffset), 0.0, max);
            sanityBuffer.put(id, buffered);
            lastModifierOffset.put(id, offset);
        }
        double clamped = clamp(buffered, 0.0, max);
        if (Math.abs(clamped - buffered) > 1e-9) {
            sanityBuffer.put(id, clamped);
            buffered = clamped;
        }
        if (!force && now % SANITY_SYNC_INTERVAL_TICKS != 0L) {
            return;
        }
        double quantized = Math.round(buffered / SANITY_SYNC_STEP) * SANITY_SYNC_STEP;
        quantized = clamp(quantized, 0.0, max);
        double desiredBase = quantized - offset;
        if (Math.abs(desiredBase - inst.getBaseValue()) > 1e-9) {
            inst.setBaseValue(desiredBase);
            lastWrittenBase.put(id, inst.getBaseValue());
        }
    }

    private static void applyDelta(ServerPlayer player, double delta) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || delta == 0.0) {
            return;
        }
        if (creativeExempt(player, cfg)) {
            return;
        }
        if (delta < 0.0) {
            delta *= lossMultiplier(player, cfg);
        }
        setSanity(player, getSanity(player) + delta);
    }

    private static double lossMultiplier(ServerPlayer player, SanityServerConfig cfg) {
        long now = now(player);
        if (now < vulnerabilityUntil.getOrDefault(player.getUUID(), 0L)) {
            return cfg.getSoulElixirVulnerabilityMultiplier();
        }
        return 1.0;
    }

    private static int computeRawStage(double sanity, double max) {
        if (sanity >= max * CLEAR_FRACTION) {
            return STAGE_CLEAR;
        }
        if (sanity >= max * FRACTURED_FRACTION) {
            return STAGE_SHAKEN;
        }
        return STAGE_FRACTURED;
    }

    private static int currentStage(ServerPlayer player, SanityServerConfig cfg) {
        Integer s = stageState.get(player.getUUID());
        if (s != null) {
            return s;
        }
        return computeRawStage(getSanity(player), getMaxSanity(player));
    }

    // ===== 生命周期 =====

    public static void onPlayerJoin(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        UUID id = player.getUUID();
        // 理智上限：base 以服务端配置 maxValue 为准，属性修饰符叠加其上
        AttributeInstance maxInst = maxSanityInstance(player);
        if (maxInst != null) {
            maxInst.setBaseValue(cfg.getMaxValue());
        }
        double max = getMaxSanity(player);
        AttributeInstance sanityInst = sanityInstance(player);
        if (!SanityStore.isMigrated(player)) {
            double initial;
            if (SanityStore.isInitialized(player)) {
                double legacy = SanityStore.getSanity(player);
                initial = Double.isFinite(legacy) ? legacy : max;
            } else {
                initial = max;
                SanityStore.setLockEnd(player, 0L);
            }
            initial = clamp(initial, 0.0, max);
            if (sanityInst != null) {
                sanityInst.setBaseValue(initial);
            }
            SanityStore.setMigrated(player, true);
            SanityStore.setInitialized(player, true);
        } else if (sanityInst != null) {
            // 已迁移：以属性值为准，并按当前有效上限夹紧
            sanityInst.setBaseValue(clamp(sanityInst.getValue(), 0.0, max));
        }
        initSanityBuffer(player);
        setSanity(player, getSanity(player));
        lastHealth.put(id, player.getHealth());
        sleeping.remove(id);
        mishapTokens.put(id, cfg.getMishapBurstCap());
        mishapTokenTick.put(id, now(player));
        inEnemyDomain.remove(id);
        inCrystalAura.remove(id);
        domainExitGraceUntil.remove(id);
        calmCooldownUntil.remove(id);
        calmMsgThrottleUntil.remove(id);
        breachGraceUntil.remove(id);
        fractureBannerCooldownUntil.remove(id);
        voidInSince.remove(id);
        voidWhisperStage.remove(id);
        dispelWindowStart.remove(id);
        dispelWindowAccum.remove(id);
        sent.remove(id);
        clairvoyanceUntil.remove(id);
        shieldUntil.remove(id);
        vulnerabilityUntil.remove(id);
        calmingRegenUntil.remove(id);
        psychicResilienceUntil.remove(id);
        nextNightmareAt.remove(id);
        burnUntil.remove(id);
        shieldDurability.remove(id);
        shieldMaxDurability.remove(id);
        nightmareRestoreWindowStart.remove(id);
        nightmareRestoreAccum.remove(id);
        stageState.put(id, computeRawStage(getSanity(player), max));
        flushSanityAttribute(player, now(player), true);
        sendSync(player);
    }

    public static void onPlayerLeave(ServerPlayer player) {
        UUID id = player.getUUID();
        lastHealth.remove(id);
        sleeping.remove(id);
        mishapTokens.remove(id);
        mishapTokenTick.remove(id);
        domainExitGraceUntil.remove(id);
        inEnemyDomain.remove(id);
        inCrystalAura.remove(id);
        calmCooldownUntil.remove(id);
        calmMsgThrottleUntil.remove(id);
        breachGraceUntil.remove(id);
        fractureBannerCooldownUntil.remove(id);
        stageState.remove(id);
        voidInSince.remove(id);
        voidWhisperStage.remove(id);
        dispelWindowStart.remove(id);
        dispelWindowAccum.remove(id);
        sent.remove(id);
        enabledSent.remove(id);
        clairvoyanceUntil.remove(id);
        shieldUntil.remove(id);
        vulnerabilityUntil.remove(id);
        calmingRegenUntil.remove(id);
        psychicResilienceUntil.remove(id);
        nextNightmareAt.remove(id);
        burnUntil.remove(id);
        shieldDurability.remove(id);
        shieldMaxDurability.remove(id);
        nightmareRestoreWindowStart.remove(id);
        nightmareRestoreAccum.remove(id);
        sanityBuffer.remove(id);
        lastWrittenBase.remove(id);
        lastModifierOffset.remove(id);
    }

    public static void clearAll() {
        lastHealth.clear();
        sleeping.clear();
        mishapTokens.clear();
        mishapTokenTick.clear();
        domainExitGraceUntil.clear();
        inEnemyDomain.clear();
        inCrystalAura.clear();
        calmCooldownUntil.clear();
        calmMsgThrottleUntil.clear();
        breachGraceUntil.clear();
        fractureBannerCooldownUntil.clear();
        stageState.clear();
        voidInSince.clear();
        voidWhisperStage.clear();
        dispelWindowStart.clear();
        dispelWindowAccum.clear();
        sent.clear();
        enabledSent.clear();
        clairvoyanceUntil.clear();
        shieldUntil.clear();
        vulnerabilityUntil.clear();
        calmingRegenUntil.clear();
        psychicResilienceUntil.clear();
        nextNightmareAt.clear();
        burnUntil.clear();
        shieldDurability.clear();
        shieldMaxDurability.clear();
        nightmareRestoreWindowStart.clear();
        nightmareRestoreAccum.clear();
        sanityBuffer.clear();
        lastWrittenBase.clear();
        lastModifierOffset.clear();
    }

    // ===== 服务端 tick =====

    public static void tick(ServerLevel level) {
        SanityServerConfig cfg = cfg();
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        long now = now(level);
        if (!cfg.getEnabled()) {
            for (ServerPlayer player : level.players()) {
                UUID id = player.getUUID();
                Boolean was = enabledSent.get(id);
                if (was == null || was) {
                    sendSync(player);
                }
                enabledSent.put(id, false);
                lastHealth.put(id, player.getHealth());
            }
            return;
        }
        for (ServerPlayer player : level.players()) {
            UUID id = player.getUUID();
            Float prevHealth = lastHealth.get(id);
            if (prevHealth != null && prevHealth <= 0.0f && player.getHealth() > 0.0f) {
                applyDeathRestore(player);
            }
            tickPlayer(player, level, now, cfg);
            lastHealth.put(id, player.getHealth());
        }
    }

    private static void tickPlayer(ServerPlayer player, ServerLevel level, long now, SanityServerConfig cfg) {
        UUID id = player.getUUID();
        double max = getMaxSanity(player);

        if (!Boolean.TRUE.equals(enabledSent.get(id))) {
            sendSync(player);
        }

        // 睡眠恢复：由睡转醒且存活
        boolean isSleeping = player.isSleeping();
        Boolean prevSleeping = sleeping.get(id);
        if (prevSleeping != null && prevSleeping && !isSleeping && player.getHealth() > 0.0f) {
            double beforeSleepRestore = getSanity(player);
            double frac = cfg.getSleepRestoreFraction();
            if (frac > 0.0 && !creativeExempt(player, cfg)) {
                double target = max * frac;
                if (getSanity(player) < target) {
                    setSanity(player, target);
                    sendSync(player);
                }
            }
            // 梦境低语：入睡前理智偏低时，睡醒有概率收到一条字幕
            double dreamThreshold = scaleThreshold(cfg.getDreamWhisperThreshold(), cfg, max);
            if (cfg.getEnableDreamWhisper() && beforeSleepRestore < dreamThreshold
                && player.getRandom().nextDouble() < cfg.getDreamWhisperChance()) {
                int roll = player.getRandom().nextInt(3);
                sendBanner(player, roll == 0 ? MsgSanitySyncS2C.BANNER_DREAM_1
                    : roll == 1 ? MsgSanitySyncS2C.BANNER_DREAM_2 : MsgSanitySyncS2C.BANNER_DREAM_3);
            }
        }
        sleeping.put(id, isSleeping);

        double sanity = getSanity(player);

        // 创造/旁观豁免：拉满并清锁
        if (creativeExempt(player, cfg)) {
            if (sanity < max - EPS) {
                setSanity(player, max);
                sanity = max;
            }
            if (SanityStore.getLockEnd(player) > 0L) {
                SanityStore.setLockEnd(player, 0L);
            }
            int stage = computeRawStage(sanity, max);
            stageState.put(id, stage);
            flushSanityAttribute(player, now, true);
            syncThrottled(player, now, stage, false);
            return;
        }

        // 令牌桶回填
        refillTokens(player, now, cfg);

        // 环境扫描
        if (now % 10L == 0L) {
            boolean inEnemy = AreaField.INSTANCE.findForeignContaining(level, player.position(), id) != null;
            inEnemyDomain.put(id, inEnemy);
            if (inEnemy) {
                long graceTicks = Math.round(cfg.getDomainExitGraceSeconds() * 20.0);
                domainExitGraceUntil.put(id, now + graceTicks);
            }
        }
        if (now % 20L == 0L) {
            inCrystalAura.put(id, isNearCrystal(level, player, cfg));
        }
        boolean inEnemy = Boolean.TRUE.equals(inEnemyDomain.get(id));
        boolean inCrystal = Boolean.TRUE.equals(inCrystalAura.get(id));

        // 失神锁状态
        long lockEnd = SanityStore.getLockEnd(player);
        if (lockEnd > 0L && lockEnd <= now) {
            SanityStore.setLockEnd(player, 0L);
            long graceTicks = Math.round(cfg.getBreachReentryGraceSeconds() * 20.0);
            breachGraceUntil.put(id, now + graceTicks);
            lockEnd = 0L;
        }
        boolean locked = lockEnd > now;
        double breachThreshold = scaleThreshold(cfg.getBreachThreshold(), cfg, max);
        double breachRestore = Math.min(max, scaleThreshold(cfg.getBreachRestoreValue(), cfg, max));
        if (!locked && sanity < breachThreshold && now >= breachGraceUntil.getOrDefault(id, 0L)) {
            long lockTicks = Math.round(cfg.getBreachLockSeconds() * 20.0);
            if (SanityTruthVerse.hasVerse(player, 5)) {
                lockTicks = Math.max(20L, lockTicks - 40L);
            }
            SanityStore.setLockEnd(player, now + lockTicks);
            setSanity(player, breachRestore);
            sanity = breachRestore;
            locked = lockTicks > 0L;

            if (lockTicks > 0L) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,
                    (int) Math.min(Integer.MAX_VALUE, lockTicks + 20L), 0));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                SoundSource.PLAYERS, 1.0f, 0.6f);
            level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(),
                12, 0.6, 0.8, 0.6, 0.02);
            level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(),
                12, 0.6, 0.8, 0.6, 0.02);
            sendBanner(player, MsgSanitySyncS2C.BANNER_BREACH);
            fractureBannerCooldownUntil.put(id, now + FRACTURE_BANNER_COOLDOWN_TICKS);
            NightmareManager.spawnBreachNightmares(level, player, cfg);
        }

        // 持续消耗：敌方领域、无量空处（护盾按配置比例用耐久抵扣）
        double drain = 0.0;
        if (inEnemy) {
            drain += cfg.getEnemyDomainDrainPerSecond() / 20.0;
        }
        boolean voidLocked = InfinityVoidField.INSTANCE.isLocked(player);
        if (voidLocked) {
            drain += cfg.getInfiniteVoidDrainPerSecond() / 20.0;
            Long since = voidInSince.get(id);
            if (since == null) {
                since = now;
                voidInSince.put(id, now);
                voidWhisperStage.put(id, 0);
            }
            long elapsed = now - since;
            int whisperStage = voidWhisperStage.getOrDefault(id, 0);
            if (whisperStage == 0 && elapsed >= 60L) {
                sendBanner(player, MsgSanitySyncS2C.BANNER_COLOUR);
                voidWhisperStage.put(id, 1);
            } else if (whisperStage == 1 && elapsed >= 360L) {
                sendBanner(player, MsgSanitySyncS2C.BANNER_COLOUR);
                voidWhisperStage.put(id, 2);
            }
        } else {
            voidInSince.remove(id);
            voidWhisperStage.remove(id);
        }
        if (drain > 0.0) {
            double shielded = hasShield(player, now)
                ? absorbByShield(player, drain * cfg.getBarrierShieldDomainDrainReduction(), now) : 0.0;
            double remainDrain = Math.max(0.0, drain - shielded);
            sanity = Math.max(0.0, sanity - remainDrain * lossMultiplier(player, cfg));
            setSanity(player, sanity);
        }

        // 简易领域护盾可视化：绕身六边形薄环粒子
        if (hasShield(player, now) && now % 5L == 0L) {
            double frac = getShieldDurabilityFraction(player);
            DustParticleOptions dust = frac < 0.35 ? SHIELD_RING_LOW : SHIELD_RING_NORMAL;
            double rot = now * 0.03;
            for (int side = 0; side < 6; side++) {
                double a1 = rot + side * Math.PI / 3.0;
                double a2 = rot + (side + 1) * Math.PI / 3.0;
                for (int s = 0; s < 3; s++) {
                    double t = s / 3.0;
                    double angX = Math.cos(a1) * 1.6 * (1.0 - t) + Math.cos(a2) * 1.6 * t;
                    double angZ = Math.sin(a1) * 1.6 * (1.0 - t) + Math.sin(a2) * 1.6 * t;
                    level.sendParticles(dust, player.getX() + angX, player.getY() + 1.05,
                        player.getZ() + angZ, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }

        // 自然恢复
        boolean inGrace = now < domainExitGraceUntil.getOrDefault(id, 0L);
        if (!inEnemy && !inGrace && !voidLocked) {
            double rate = cfg.getNaturalRegenPerSecond();
            if (inCrystal) {
                rate *= cfg.getCrystalAuraRegenMultiplier();
            }
            if (locked) {
                rate *= cfg.getLockedRegenMultiplier();
            }
            if (currentStage(player, cfg) == STAGE_FRACTURED) {
                rate *= cfg.getFracturedRegenMultiplier();
            }
            if (now < calmingRegenUntil.getOrDefault(id, 0L)) {
                rate *= cfg.getCalmingPotionRegenMultiplier();
            }
            if (CurseStrikeManager.isFlowActive(player)) {
                rate *= cfg.getFlowSanityRegenMultiplier();
            }
            if (SanityTruthVerse.hasVerse(player, 11)) {
                rate *= 1.3;
            }
            if (rate > 0.0 && sanity < max) {
                sanity = Math.min(max, sanity + rate / 20.0);
                setSanity(player, sanity);
            }
        }

        // 阶段迟滞判定
        double shakenThreshold = max * CLEAR_FRACTION;
        double fracturedThreshold = max * FRACTURED_FRACTION;
        double hysteresis = scaleThreshold(cfg.getHysteresisMargin(), cfg, max);
        int prevStage = stageState.getOrDefault(id, computeRawStage(sanity, max));
        int newStage = prevStage;
        switch (prevStage) {
            case STAGE_CLEAR -> {
                if (sanity < fracturedThreshold) {
                    newStage = STAGE_FRACTURED;
                } else if (sanity < shakenThreshold) {
                    newStage = STAGE_SHAKEN;
                }
            }
            case STAGE_SHAKEN -> {
                if (sanity >= shakenThreshold + hysteresis) {
                    newStage = STAGE_CLEAR;
                } else if (sanity < fracturedThreshold) {
                    newStage = STAGE_FRACTURED;
                }
            }
            case STAGE_FRACTURED -> {
                if (sanity >= shakenThreshold + hysteresis) {
                    newStage = STAGE_CLEAR;
                } else if (sanity >= fracturedThreshold + hysteresis) {
                    newStage = STAGE_SHAKEN;
                }
            }
            default -> newStage = computeRawStage(sanity, max);
        }
        stageState.put(id, newStage);

        // 跌入濒裂时下发 E4 字幕（60 秒冷却）
        if (newStage == STAGE_FRACTURED && prevStage < STAGE_FRACTURED && !locked
            && now >= fractureBannerCooldownUntil.getOrDefault(id, 0L)) {
            sendBanner(player, MsgSanitySyncS2C.BANNER_FRACTURE);
            fractureBannerCooldownUntil.put(id, now + FRACTURE_BANNER_COOLDOWN_TICKS);
        }

        flushSanityAttribute(player, now, false);
        syncThrottled(player, now, newStage, locked);
        tickClairvoyance(player, level, now);
        tickNightmares(player, level, now, cfg, newStage, locked);
    }

    private static void tickClairvoyance(ServerPlayer player, ServerLevel level, long now) {
        UUID id = player.getUUID();
        Long until = clairvoyanceUntil.get(id);
        if (until == null) {
            return;
        }
        if (now >= until) {
            clairvoyanceUntil.remove(id);
            HexSpoonNetworking.sendToPlayer(player, new MsgClairvoyanceS2C(List.of(), false));
        } else if (now % 20L == 0L) {
            sendClairvoyance(player);
        }
    }

    private static void sendClairvoyance(ServerPlayer player) {
        ServerLevel level = player.level();
        List<BlockPos> positions = scanBuddingAmethyst(level, player.blockPosition(), 64);
        HexSpoonNetworking.sendToPlayer(player, new MsgClairvoyanceS2C(positions, true));
    }

    private static List<BlockPos> scanBuddingAmethyst(ServerLevel level, BlockPos center, int radius) {
        List<BlockPos> result = new ArrayList<>();
        int minChunkX = (center.getX() - radius) >> 4;
        int maxChunkX = (center.getX() + radius) >> 4;
        int minChunkZ = (center.getZ() - radius) >> 4;
        int maxChunkZ = (center.getZ() + radius) >> 4;
        int minY = Math.max(level.getMinY(), center.getY() - radius);
        int maxY = Math.min(level.getMaxY(), center.getY() + radius);
        ServerChunkCache chunkCache = level.getChunkSource();
        long r2 = (long) radius * radius;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LevelChunk chunk = chunkCache.getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section == null) {
                        continue;
                    }
                    int baseY = level.getMinY() + (i << 4);
                    if (baseY + 15 < minY || baseY > maxY) {
                        continue;
                    }
                    if (!section.maybeHas(s -> s.is(Blocks.BUDDING_AMETHYST))) {
                        continue;
                    }
                    for (int lx = 0; lx < 16; lx++) {
                        for (int ly = 0; ly < 16; ly++) {
                            for (int lz = 0; lz < 16; lz++) {
                                if (!section.getBlockState(lx, ly, lz).is(Blocks.BUDDING_AMETHYST)) {
                                    continue;
                                }
                                int x = (cx << 4) + lx;
                                int y = baseY + ly;
                                int z = (cz << 4) + lz;
                                long dx = x - center.getX();
                                long dy = y - center.getY();
                                long dz = z - center.getZ();
                                if (dx * dx + dy * dy + dz * dz <= r2) {
                                    result.add(new BlockPos(x, y, z));
                                }
                            }
                        }
                    }
                }
            }
        }
        return result;
    }

    private static void tickNightmares(ServerPlayer player, ServerLevel level, long now,
        SanityServerConfig cfg, int stage, boolean locked) {
        UUID id = player.getUUID();
        if (!cfg.getEnableNightmares() || stage != STAGE_FRACTURED || locked) {
            nextNightmareAt.remove(id);
            return;
        }
        long next = nextNightmareAt.getOrDefault(id, -1L);
        if (next < 0L) {
            nextNightmareAt.put(id, now + randomNightmareCooldown(cfg, level));
            return;
        }
        if (now >= next) {
            nextNightmareAt.put(id, now + randomNightmareCooldown(cfg, level));
            if (getSanity(player) < cfg.getNightmareManifestThreshold()) {
                NightmareManager.spawnManifest(level, player);
            } else {
                NightmareManager.spawnHeart(level, player);
            }
        }
    }

    private static long randomNightmareCooldown(SanityServerConfig cfg, ServerLevel level) {
        double base = cfg.getNightmareSpawnCooldownSeconds() * 20.0;
        double factor = 0.75 + level.getRandom().nextDouble() * 0.5;
        return Math.max(20L, Math.round(base * factor));
    }

    private static void refillTokens(ServerPlayer player, long now, SanityServerConfig cfg) {
        UUID id = player.getUUID();
        double tokens = mishapTokens.getOrDefault(id, cfg.getMishapBurstCap());
        Long last = mishapTokenTick.get(id);
        if (last != null) {
            long dt = Math.max(0L, now - last);
            if (dt > 0L) {
                tokens = Math.min(cfg.getMishapBurstCap(),
                    tokens + cfg.getMishapMaxPerSecond() * dt / 20.0);
            }
        }
        mishapTokens.put(id, tokens);
        mishapTokenTick.put(id, now);
    }

    private static boolean isNearCrystal(ServerLevel level, ServerPlayer player, SanityServerConfig cfg) {
        int r = (int) Math.floor(cfg.getCrystalAuraRadius());
        if (r <= 0) {
            return false;
        }
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(
            center.offset(-r, -r, -r), center.offset(r, r, r))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.AMETHYST_CLUSTER) || state.is(Blocks.AMETHYST_BLOCK)) {
                return true;
            }
        }
        return false;
    }

    // ===== 死亡/重生 =====

    private static void applyDeathRestore(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        double max = getMaxSanity(player);
        String mode = cfg.getDeathSanityMode();
        double target;
        if ("full".equals(mode)) {
            target = max;
        } else if ("keep".equals(mode)) {
            double floor = Math.min(max, scaleThreshold(cfg.getBreachRestoreValue(), cfg, max));
            target = Math.max(getSanity(player), floor);
        } else {
            target = max * cfg.getDeathRestoreFraction();
        }
        setSanity(player, clamp(target, 0.0, max));
        SanityStore.setLockEnd(player, 0L);
        UUID id = player.getUUID();
        breachGraceUntil.put(id, now(player) + Math.round(cfg.getBreachReentryGraceSeconds() * 20.0));
        stageState.put(id, computeRawStage(getSanity(player), max));
        sendSync(player);
    }

    // ===== 各类触发回调 =====

    public static void onMishapsObserved(ServerPlayer caster, List<Mishap> mishaps) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || mishaps == null || mishaps.isEmpty()) {
            return;
        }
        if (creativeExempt(caster, cfg)) {
            return;
        }
        double cost = cfg.getMishapSanityCost();
        if (cost <= 0.0) {
            return;
        }
        long now = now(caster);
        refillTokens(caster, now, cfg);
        UUID id = caster.getUUID();
        double tokens = mishapTokens.getOrDefault(id, cfg.getMishapBurstCap());
        for (Mishap mishap : mishaps) {
            if (!shouldCountMishap(mishap, cfg)) {
                continue;
            }
            double allowed = Math.min(cost, tokens);
            if (allowed <= 0.0) {
                break;
            }
            tokens -= allowed;
            applyDelta(caster, -allowed);
        }
        mishapTokens.put(id, tokens);
        mishapTokenTick.put(id, now);
    }

    private static boolean shouldCountMishap(Mishap mishap, SanityServerConfig cfg) {
        if (mishap instanceof MishapDisallowedSpell disallowed) {
            String type = disallowed.getType();
            if ("sanity_broken".equals(type) || "void_locked".equals(type)
                || "sanity_low".equals(type) || "sanity_reversal_low_health".equals(type)) {
                return false;
            }
            return !cfg.getMishapIgnoreDisallowed();
        }
        return true;
    }

    public static void onOvercastHealthLost(ServerPlayer caster, float healthLost) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || healthLost <= 0.0f || cfg.getOvercastHealthToSanity() <= 0.0) {
            return;
        }
        if (creativeExempt(caster, cfg)) {
            return;
        }
        double loss = healthLost * cfg.getOvercastHealthToSanity();
        if (currentStage(caster, cfg) == STAGE_FRACTURED) {
            loss *= cfg.getFracturedOvercastSanityMultiplier();
        }
        if (SanityTruthVerse.hasVerse(caster, 10)) {
            loss *= 0.8;
        }
        applyDelta(caster, -loss);
    }

    public static void onDomainDispelled(ServerLevel level, UUID victimOwner, UUID attackerOwner) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || cfg.getDomainDispelledSanityCost() <= 0.0) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        ServerPlayer victim = server.getPlayerList().getPlayer(victimOwner);
        if (victim == null || creativeExempt(victim, cfg)) {
            return;
        }
        long now = now(level);
        UUID id = victim.getUUID();
        long start = dispelWindowStart.getOrDefault(id, -1L);
        double accum = dispelWindowAccum.getOrDefault(id, 0.0);
        if (start < 0L || now - start >= 20L) {
            start = now;
            accum = 0.0;
        }
        double allowed = Math.max(0.0, cfg.getDomainDispelMaxPerSecond() - accum);
        double cost = Math.min(cfg.getDomainDispelledSanityCost(), allowed);
        if (cost > 0.0) {
            accum += cost;
            applyDelta(victim, -cost);
        }
        dispelWindowStart.put(id, start);
        dispelWindowAccum.put(id, accum);
    }

    public static void onInfiniteVoidHit(ServerLevel level, ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || creativeExempt(player, cfg)) {
            return;
        }
        double before = getSanity(player);
        double hit = computeVoidSanityHit(player, cfg, 1.0, level.getGameTime());
        if (hit > 0.0) {
            applyDelta(player, -hit);
        }
        double max = getMaxSanity(player);
        double threshold = Math.min(max, scaleThreshold(cfg.getVoidExtraLockThreshold(), cfg, max));
        if (before < threshold && cfg.getVoidExtraLockPerMissingPoint() > 0.0
            && cfg.getVoidMaxExtraLockSeconds() > 0.0) {
            double extraSec = Math.min(cfg.getVoidMaxExtraLockSeconds(),
                (threshold - before) * cfg.getVoidExtraLockPerMissingPoint());
            long extraTicks = Math.round(extraSec * 20.0);
            if (extraTicks > 0L) {
                InfinityVoidField.INSTANCE.extendPlayerLock(player, extraTicks);
            }
        }
        sendSync(player);
    }

    public static void onIdleTransfiguration(ServerPlayer caster) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || cfg.getIdleTransfigurationSanityCost() <= 0.0) {
            return;
        }
        applyDelta(caster, -cfg.getIdleTransfigurationSanityCost());
    }

    public static void onMindEnvSchedule(ServerPlayer caster) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || cfg.getMindEnvScheduleSanityCost() <= 0.0) {
            return;
        }
        applyDelta(caster, -cfg.getMindEnvScheduleSanityCost());
    }

    public static boolean isLockActive(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled()) {
            return false;
        }
        long lockEnd = SanityStore.getLockEnd(player);
        return lockEnd > 0L && lockEnd > now(player);
    }

    // ===== 紫水晶主动安抚 =====

    public static boolean tryCrystalCalm(ServerPlayer player, ItemStack stack) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled()) {
            return false;
        }
        if (!player.isShiftKeyDown()) {
            return false;
        }
        boolean dust = stack.getItem() == HexItems.AMETHYST_DUST;
        boolean shard = stack.getItem() == Items.AMETHYST_SHARD;
        if (!dust && !shard) {
            return false;
        }
        double restore = (dust ? cfg.getAmethystDustRestore() : cfg.getAmethystShardRestore())
            + (SanityTruthVerse.hasVerse(player, 4) ? 4.0 : 0.0);
        if (restore <= 0.0) {
            return false;
        }
        double max = getMaxSanity(player);
        double cur = getSanity(player);
        long now = now(player);
        UUID id = player.getUUID();
        if (cur >= max - 1e-4) {
            sendThrottledOverlay(player, id, now,
                Component.translatable("hexspoon.message.sanity.full"));
            return true;
        }
        long until = calmCooldownUntil.getOrDefault(id, 0L);
        if (now < until) {
            long remainTicks = until - now;
            long remainSec = (remainTicks + 19L) / 20L;
            sendThrottledOverlay(player, id, now,
                Component.translatable("hexspoon.message.sanity.calm_cooldown", remainSec));
            return true;
        }
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        setSanity(player, Math.min(max, cur + restore));
        double calmCooldownSec = Math.max(1.0, cfg.getCrystalCalmCooldownSeconds()
            - (SanityTruthVerse.hasVerse(player, 4) ? 1.0 : 0.0));
        calmCooldownUntil.put(id, now + Math.round(calmCooldownSec * 20.0));
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(),
            16, 0.5, 0.6, 0.5, 0.02);
        sendSync(player);
        return true;
    }

    private static void sendThrottledOverlay(ServerPlayer player, UUID id, long now, Component message) {
        long until = calmMsgThrottleUntil.getOrDefault(id, 0L);
        if (now >= until) {
            player.sendOverlayMessage(message);
            calmMsgThrottleUntil.put(id, now + 20L);
        }
    }

    // ===== 同步 =====

    public static void sendSync(ServerPlayer player) {
        sendSync(player, MsgSanitySyncS2C.BANNER_NONE);
    }

    public static void sendBanner(ServerPlayer player, byte bannerKind) {
        sendSync(player, bannerKind);
    }

    private static void sendSync(ServerPlayer player, byte bannerKind) {
        SanityServerConfig cfg = cfg();
        long now = now(player);
        flushSanityAttribute(player, now, true);
        double sanity = getSanity(player);
        long lockEnd = SanityStore.getLockEnd(player);
        float lockRem = lockEnd > now ? (lockEnd - now) / 20.0f : 0.0f;
        long calmUntil = calmCooldownUntil.getOrDefault(player.getUUID(), 0L);
        float calmRem = calmUntil > now ? (calmUntil - now) / 20.0f : 0.0f;
        long shieldUntilTick = shieldUntil.getOrDefault(player.getUUID(), 0L);
        float shieldRem = shieldUntilTick > now ? (shieldUntilTick - now) / 20.0f : 0.0f;

        byte flags = 0;
        if (cfg.getEnabled()) flags |= MsgSanitySyncS2C.FLAG_ENABLED;
        if (cfg.getSanityHudEnabled()) flags |= MsgSanitySyncS2C.FLAG_HUD_ENABLED;
        if (cfg.getSanityHudShowNumber()) flags |= MsgSanitySyncS2C.FLAG_HUD_SHOW_NUMBER;
        if (cfg.getSanityHudShowInCreative()) flags |= MsgSanitySyncS2C.FLAG_HUD_SHOW_IN_CREATIVE;
        if (now < vulnerabilityUntil.getOrDefault(player.getUUID(), 0L)) flags |= MsgSanitySyncS2C.FLAG_VULNERABLE;
        byte formatOrd = "percent".equalsIgnoreCase(cfg.getSanityHudNumberFormat()) ? (byte) 1 : (byte) 0;
        byte anchorOrd;
        switch (cfg.getSanityHudAnchor() == null ? "" : cfg.getSanityHudAnchor()) {
            case "right_lower" -> anchorOrd = 1;
            case "right_upper" -> anchorOrd = 2;
            default -> anchorOrd = 0;
        }
        MsgSanitySyncS2C msg = new MsgSanitySyncS2C(
            lockRem,
            calmRem,
            flags,
            formatOrd,
            anchorOrd,
            cfg.getSanityHudBarWidth(),
            cfg.getSanityHudBarLength(),
            cfg.getSanityHudOffsetX(),
            cfg.getSanityHudOffsetY(),
            (float) cfg.getSanityVisualIntensity(),
            shieldRem,
            bannerKind,
            getBurnRemainingSeconds(player),
            (float) CurseStrikeManager.getFlowRemainingSeconds(player),
            (float) getShieldDurabilityFraction(player)
        );
        HexSpoonNetworking.sendToPlayer(player, msg);
        UUID id = player.getUUID();
        enabledSent.put(id, cfg.getEnabled());
        if (bannerKind == MsgSanitySyncS2C.BANNER_NONE) {
            sent.put(id, new SentSnapshot(sanity, currentStage(player, cfg), now));
        }
    }

    private static void syncThrottled(ServerPlayer player, long now, int stage, boolean locked) {
        UUID id = player.getUUID();
        double sanity = getSanity(player);
        SentSnapshot s = sent.get(id);
        long interval = locked ? 10L : 20L;
        if (s == null || Math.abs(s.sanity - sanity) >= 0.5 || s.stage != stage
            || now - s.tick >= interval) {
            sendSync(player);
        }
    }

    // ===== 供命令查询 =====

    public static String stageName(ServerPlayer player) {
        return switch (currentStage(player, cfg())) {
            case STAGE_CLEAR -> "clear";
            case STAGE_SHAKEN -> "shaken";
            default -> "fractured";
        };
    }

    public static void adminSet(ServerPlayer target, double value) {
        setSanity(target, value);
        sendSync(target);
    }

    public static void adminAdd(ServerPlayer target, double delta) {
        setSanity(target, getSanity(target) + delta);
        sendSync(target);
    }

    /** Boss 领域等外部领域每秒理智损耗；由调用方按秒（每 20 tick）调用一次。 */
    public static void applyExternalDomainDrain(ServerPlayer player, double perSecond) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || perSecond <= 0.0 || creativeExempt(player, cfg)) {
            return;
        }
        long now = now(player);
        double drain = perSecond;
        if (hasShield(player, now)) {
            double absorbed = absorbByShield(player, drain * cfg.getBarrierShieldDomainDrainReduction(), now);
            drain = Math.max(0.0, drain - absorbed);
        }
        if (drain > 0.0) {
            applyDelta(player, -drain);
        }
        sendSync(player);
    }

    // ===== 二期：法术与消耗品接口 =====

    public static double getSanityPercent(ServerPlayer player) {
        double max = getMaxSanity(player);
        if (max <= 0.0) {
            return 0.0;
        }
        return getSanity(player) / max * 100.0;
    }

    public static double restoreSanity(ServerPlayer player, double requested) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || requested <= 0.0 || creativeExempt(player, cfg)) {
            return 0.0;
        }
        double max = getMaxSanity(player);
        double cur = getSanity(player);
        double actual = Math.min(requested, Math.max(0.0, max - cur));
        if (actual <= EPS) {
            return 0.0;
        }
        setSanity(player, cur + actual);
        sendSync(player);
        return actual;
    }

    /** 濒裂狂喜：濒裂阶段且未失神时，玩家任意手段施法的媒质消耗折扣生效。 */
    public static boolean isFracturedDiscountActive(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableFracturedDiscount()) {
            return false;
        }
        if (creativeExempt(player, cfg)) {
            return false;
        }
        if (isLockActive(player)) {
            return false;
        }
        return currentStage(player, cfg) == STAGE_FRACTURED;
    }

    private static boolean hasShield(ServerPlayer player, long now) {
        return now < shieldUntil.getOrDefault(player.getUUID(), 0L);
    }

    public static void startBarrierShield(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableBarrierShield()) {
            return;
        }
        long n = now(player);
        long until = n + Math.round(cfg.getBarrierShieldDurationSeconds() * 20.0);
        UUID id = player.getUUID();
        double durability = cfg.getBarrierShieldDurability()
            * (SanityTruthVerse.hasVerse(player, 0) ? 1.25 : 1.0);
        shieldUntil.put(id, until);
        shieldDurability.put(id, durability);
        shieldMaxDurability.put(id, durability);
        sendSync(player);
    }

    public static void applyPsychicShock(ServerPlayer caster, ServerPlayer target) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnablePsychicShock()) {
            return;
        }
        long now = now(caster);
        UUID targetId = target.getUUID();
        double dmg = cfg.getPsychicShockTargetSanityDamage();
        if (now < psychicResilienceUntil.getOrDefault(targetId, 0L)) {
            dmg *= cfg.getPsychicShockResilienceMultiplier();
        }
        // 简易领域护盾：用护盾耐久优先吸收精神冲击，余下部分才伤理智
        if (dmg > 0.0 && hasShield(target, now)) {
            double absorbed = absorbByShield(target, dmg, now);
            dmg = Math.max(0.0, dmg - absorbed);
        }
        if (dmg > 0.0) {
            applyDelta(target, -dmg);
        }
        long resTicks = Math.round(cfg.getPsychicShockResilienceSeconds() * 20.0);
        if (resTicks > 0L) {
            psychicResilienceUntil.put(targetId, now + resTicks);
        }
        if (cfg.getPsychicShockSelfSanityCost() > 0.0) {
            applyDelta(caster, -cfg.getPsychicShockSelfSanityCost());
        }
        sendSync(target);
        sendSync(caster);
    }

    public static void startClairvoyance(ServerPlayer player, int seconds) {
        if (seconds <= 0) {
            return;
        }
        long until = now(player) + seconds * 20L;
        clairvoyanceUntil.put(player.getUUID(), until);
        sendClairvoyance(player);
    }

    public static void onNightmareTouch(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableNightmares()) {
            return;
        }
        if (cfg.getNightmareTouchSanityCost() > 0.0) {
            applyDelta(player, -cfg.getNightmareTouchSanityCost());
            sendSync(player);
        }
    }

    /** 外部心理冲击（如 Boss 魔弹命中的理智震伤），走护盾吸收与损失倍率结算。 */
    public static void applyMentalImpact(ServerPlayer player, double amount) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || amount <= 0.0 || creativeExempt(player, cfg)) {
            return;
        }
        long now = now(player);
        double left = amount;
        if (hasShield(player, now)) {
            double absorbed = absorbByShield(player, left * cfg.getBarrierShieldDomainDrainReduction(), now);
            left = Math.max(0.0, left - absorbed);
        }
        if (left > 0.0) {
            applyDelta(player, -left);
        }
        sendSync(player);
    }

    /** 显形梦魇触碰：扣理智更高，但佩戴「守夜」词条可减半。 */
    public static void onManifestNightmareTouch(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableNightmares()) {
            return;
        }
        double cost = cfg.getManifestTouchSanityCost()
            * (SanityTruthVerse.hasVerse(player, 6) ? 0.5 : 1.0);
        if (cost > 0.0) {
            applyDelta(player, -cost);
            sendSync(player);
        }
    }

    public static boolean consumeSoulElixir(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableSoulElixir()) {
            return false;
        }
        long now = now(player);
        double max = getMaxSanity(player);
        setSanity(player, Math.min(max, getSanity(player) + cfg.getSoulElixirRestore()));
        long vulTicks = Math.round(cfg.getSoulElixirVulnerabilitySeconds() * 20.0);
        if (vulTicks > 0L) {
            vulnerabilityUntil.put(player.getUUID(), now + vulTicks);
        }
        sendSync(player);
        return true;
    }

    public static boolean consumeCalmingPotion(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableCalmingPotion()) {
            return false;
        }
        long now = now(player);
        vulnerabilityUntil.remove(player.getUUID());
        long durTicks = Math.round(cfg.getCalmingPotionDurationSeconds() * 20.0);
        if (durTicks > 0L) {
            calmingRegenUntil.put(player.getUUID(), now + durTicks);
        }
        sendSync(player);
        return true;
    }

    public static void adminReset(ServerPlayer target) {
        double max = getMaxSanity(target);
        setSanity(target, max);
        SanityStore.setLockEnd(target, 0L);
        UUID id = target.getUUID();
        calmCooldownUntil.remove(id);
        calmMsgThrottleUntil.remove(id);
        breachGraceUntil.remove(id);
        fractureBannerCooldownUntil.remove(id);
        stageState.put(id, computeRawStage(getSanity(target), max));
        sendSync(target);
    }

    // ===== 三期：护盾耐久、燃思抵扣、理智反转、参悟与梦魇回理智 =====

    private static double getShieldDurabilityFraction(ServerPlayer player) {
        long now = now(player);
        if (!hasShield(player, now)) {
            return 0.0;
        }
        UUID id = player.getUUID();
        double max = shieldMaxDurability.getOrDefault(id, 0.0);
        double cur = shieldDurability.getOrDefault(id, 0.0);
        if (max <= 1e-6 || cur <= 0.0) {
            return 0.0;
        }
        return clamp(cur / max, 0.0, 1.0);
    }

    /** 用护盾耐久吸收指定数值的精神冲击/理智损耗，返回实际吸收的量。耐久耗尽时护盾碎裂。 */
    private static double absorbByShield(ServerPlayer player, double amount, long now) {
        if (amount <= 0.0 || !hasShield(player, now)) {
            return 0.0;
        }
        UUID id = player.getUUID();
        double cur = shieldDurability.getOrDefault(id, 0.0);
        if (cur <= 0.0) {
            shieldUntil.remove(id);
            shieldDurability.remove(id);
            shieldMaxDurability.remove(id);
            return 0.0;
        }
        double used = Math.min(cur, amount);
        double rem = cur - used;
        if (rem <= 1e-4) {
            shieldUntil.remove(id);
            shieldDurability.remove(id);
            shieldMaxDurability.remove(id);
            ServerLevel level = player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 0.9f, 1.1f);
            player.sendOverlayMessage(Component.translatable("hexspoon.message.sanity.shield_break"));
            sendSync(player);
        } else {
            shieldDurability.put(id, rem);
        }
        return used;
    }

    /** 简易领域护盾减免无量空处锁定 tick：每削减 5 tick 锁定消耗 2 点护盾耐久。 */
    public static int mitigateVoidLockTicks(ServerPlayer player, int baseTicks) {
        if (baseTicks <= 0) {
            return 0;
        }
        SanityServerConfig cfg = cfg();
        long now = now(player);
        if (!cfg.getEnabled() || !hasShield(player, now)) {
            return baseTicks;
        }
        UUID id = player.getUUID();
        double cur = shieldDurability.getOrDefault(id, 0.0);
        if (cur <= 0.0) {
            return baseTicks;
        }
        int desired = (int) Math.floor(baseTicks * cfg.getBarrierShieldVoidLockReduction());
        int affordable = (int) Math.floor(cur / 2.0 * 5.0);
        int reduction = Math.min(desired, affordable);
        if (reduction <= 0) {
            return baseTicks;
        }
        absorbByShield(player, reduction / 5.0 * 2.0, now);
        return baseTicks - reduction;
    }

    private static double computeVoidSanityHit(ServerPlayer player, SanityServerConfig cfg,
                                               double multiplier, long now) {
        double hit = cfg.getInfiniteVoidHitSanity() * multiplier;
        if (SanityTruthVerse.hasVerse(player, 8)) {
            hit *= 0.8;
        }
        if (hit <= 0.0) {
            return 0.0;
        }
        double absorbed = absorbByShield(player, hit * cfg.getBarrierShieldVoidHitShieldShare(), now);
        return Math.max(0.0, hit - absorbed);
    }

    /** 由净化锚点屏障触发的无量空处理智冲击：只扣（被护盾减免后的）理智，不施加也不改变任何领域锁。 */
    public static void applyVoidSanityOnly(ServerLevel level, ServerPlayer player, double multiplier) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || creativeExempt(player, cfg)) {
            return;
        }
        double hit = computeVoidSanityHit(player, cfg, multiplier, now(player));
        if (hit > 0.0) {
            applyDelta(player, -hit);
        }
        sendSync(player);
    }

    // ----- 燃思 -----

    public static void startSanityBurn(ServerPlayer player, double seconds) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableSanityBurn()) {
            return;
        }
        burnUntil.put(player.getUUID(), now(player) + Math.round(seconds * 20.0));
        sendSync(player);
    }

    public static boolean isBurnActive(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        return cfg.getEnabled() && cfg.getEnableSanityBurn()
            && now(player) < burnUntil.getOrDefault(player.getUUID(), 0L);
    }

    public static float getBurnRemainingSeconds(ServerPlayer player) {
        long rem = burnUntil.getOrDefault(player.getUUID(), 0L) - now(player);
        return rem > 0L ? rem / 20.0f : 0.0f;
    }

    /**
     * 燃思抵扣：把未付清的媒质余量按汇率折算成理智扣除。
     * simulate=true 时只计算不扣理智；保底理智线防止自动抵扣把自己烧进失神锁。
     */
    public static long payWithBurningSanity(ServerPlayer player, long remainingMedia, boolean simulate) {
        if (remainingMedia <= 0L) {
            return remainingMedia;
        }
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || !cfg.getEnableSanityBurn() || creativeExempt(player, cfg)) {
            return remainingMedia;
        }
        if (!isBurnActive(player) || isLockActive(player)) {
            return remainingMedia;
        }
        double floor = Math.max(cfg.getBreachThreshold() + 0.5, cfg.getBurnSanityFloor());
        double avail = Math.max(0.0, getSanity(player) - floor);
        double dustPerSanity = cfg.getBurnDustPerSanity()
            * (SanityTruthVerse.hasVerse(player, 1) ? 1.25 : 1.0);
        double perPointUnits = dustPerSanity * MediaConstants.DUST_UNIT;
        long coverUnits = Math.min(remainingMedia, (long) Math.floor(avail * perPointUnits));
        if (coverUnits <= 0L) {
            return remainingMedia;
        }
        if (!simulate) {
            setSanity(player, getSanity(player) - coverUnits / perPointUnits);
            sendSync(player);
        }
        return remainingMedia - coverUnits;
    }

    /** 反转术式专用理智增减（正数恢复、负数扣除），不受创造豁免拦截，由调用方校验生命/理智条件。 */
    public static void applyReversalSanity(ServerPlayer player, double delta) {
        setSanity(player, getSanity(player) + delta);
        sendSync(player);
    }

    // ----- 真理之册页参悟理智上限 -----

    public static double getTruthSanityBonus(ServerPlayer player) {
        AttributeInstance inst = maxSanityInstance(player);
        if (inst == null) {
            return 0.0;
        }
        AttributeModifier mod = inst.getModifier(TRUTH_ATTUNEMENT_ID);
        return mod != null ? mod.amount() : 0.0;
    }

    /** 参悟一张册页增加理智上限；达到配置封顶时返回 false 且不改动任何数据。 */
    public static boolean addTruthSanityBonus(ServerPlayer player) {
        SanityServerConfig cfg = cfg();
        AttributeInstance inst = maxSanityInstance(player);
        if (inst == null) {
            return false;
        }
        double cur = getTruthSanityBonus(player);
        double remaining = cfg.getTruthSanityBonusCap() - cur;
        if (remaining < 1e-4) {
            return false;
        }
        double step = Math.min(cfg.getTruthSanityBonusPerPage(), remaining);
        inst.addOrReplacePermanentModifier(new AttributeModifier(
            TRUTH_ATTUNEMENT_ID, cur + step, AttributeModifier.Operation.ADD_VALUE));
        sendSync(player);
        return true;
    }

    // ----- 梦魇击杀回理智（每分钟防刷上限） -----

    public static void grantNightmareRestore(ServerPlayer player, double amount) {
        SanityServerConfig cfg = cfg();
        if (!cfg.getEnabled() || amount <= 0.0 || creativeExempt(player, cfg)) {
            return;
        }
        long now = now(player);
        UUID id = player.getUUID();
        long start = nightmareRestoreWindowStart.getOrDefault(id, -1L);
        double accum = nightmareRestoreAccum.getOrDefault(id, 0.0);
        if (start < 0L || now - start >= 1200L) {
            start = now;
            accum = 0.0;
        }
        double cap = cfg.getNightmareRestoreCapPerMinute();
        double allowed = Math.min(amount, Math.max(0.0, cap - accum));
        if (allowed > 0.0) {
            setSanity(player, Math.min(getMaxSanity(player), getSanity(player) + allowed));
            sendSync(player);
        }
        nightmareRestoreWindowStart.put(id, start);
        nightmareRestoreAccum.put(id, accum + Math.max(0.0, allowed));
    }
}
