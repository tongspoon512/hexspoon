package dev.hexspoon.curse;

import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import dev.hexspoon.HexSpoon;
import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.config.SanityServerConfig;
import dev.hexspoon.sanity.SanityTruthVerse;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 咒力打击（黑闪）的同 tick 伤害合并管理器。
 *
 * <p>两种时序都在同一个服务端 tick 内合并，并在 tick 末统一结算：
 * <ul>
 *   <li>先施法后攻击：施法登记待结算项；本 tick 内玩家对该目标的近战物理伤害被拦截取消，
 *       记录物理伤害 P，tick 末结算 (P + 5)^2.5。</li>
 *   <li>先攻击后施法：近战伤害正常结算时记录 P 与实际扣血；若本 tick 内随后对同一目标施法，
 *       立刻补回扣血（原先物理伤害不起效）并登记待结算项，tick 末结算 (P + 5)^2.5。</li>
 * </ul>
 * 若施法后本 tick 内没有接上近战攻击，则只造成 5 点伤害。
 */
public final class CurseStrikeManager {
    public static final ResourceKey<DamageType> CURSE_STRIKE_TYPE =
        ResourceKey.create(Registries.DAMAGE_TYPE, HexSpoon.id("curse_strike"));

    private static final double NORMAL_DAMAGE = 5.0;
    private static final double MAX_BLACK_FLASH_DAMAGE = 10000.0;

    private record Key(UUID caster, int targetId) {
    }

    private static final class Pending {
        final ServerPlayer caster;
        final LivingEntity target;
        final long tick;
        float attackDamage;
        boolean attacked;

        Pending(ServerPlayer caster, LivingEntity target, long tick) {
            this.caster = caster;
            this.target = target;
            this.tick = tick;
        }
    }

    private static final class AttackRecord {
        final long tick;
        final long gameTime;
        float amount;
        float hpLost;

        AttackRecord(long tick, long gameTime) {
            this.tick = tick;
            this.gameTime = gameTime;
        }
    }

    private static long currentTick = 0L;
    // 黑闪伤害结算期间置位，供 Boss 判定本次伤害是否为黑闪（隐藏成就「无我之境」）。
    private static boolean resolvingBlackFlash = false;
    private static final Map<Key, Pending> PENDING = new HashMap<>();
    private static final Map<Key, AttackRecord> ATTACKS = new HashMap<>();
    private static final Map<Integer, Float> PRE_HEALTH = new HashMap<>();
    /** 黑闪心流结束的游戏刻（overworld gameTime）。 */
    private static final Map<java.util.UUID, Long> FLOW_UNTIL = new HashMap<>();

    private CurseStrikeManager() {
    }

    /** 施放咒力打击时调用（服务端）。 */
    public static void onCast(ServerPlayer caster, LivingEntity target) {
        if (!(target.level() instanceof ServerLevel)) {
            return;
        }
        Key key = new Key(caster.getUUID(), target.getId());
        Pending pending = new Pending(caster, target, currentTick);
        AttackRecord record = ATTACKS.get(key);
        long gameNow = target.level().getGameTime();
        long window = flowWindowTicks();
        boolean fresh = record != null && (record.tick == currentTick
            || (isFlowActive(caster) && record.gameTime >= gameNow - window && record.gameTime <= gameNow));
        if (record != null && fresh) {
            // 先攻击后施法：原先那次物理伤害不起效（能补则补回已扣血量），合并为黑闪。
            pending.attacked = true;
            pending.attackDamage = record.amount;
            ATTACKS.remove(key);
            if (target.isAlive() && record.hpLost > 0.0F) {
                float restored = Math.min(target.getMaxHealth(), target.getHealth() + record.hpLost);
                target.setHealth(restored);
            }
        }
        PENDING.put(key, pending);
    }

    /**
     * 在 LivingEntity.hurtServer 入口调用。若命中已登记的待结算目标，则拦截原物理伤害并记录 P。
     *
     * @return true 表示已拦截并取消本次伤害
     */
    public static boolean handleHurtHead(LivingEntity target, DamageSource source, float amount) {
        ServerPlayer caster = playerMeleeAttacker(source);
        if (caster == null) {
            return false;
        }
        Key key = new Key(caster.getUUID(), target.getId());
        Pending pending = PENDING.get(key);
        if (pending != null && pending.tick == currentTick && pending.target == target) {
            pending.attacked = true;
            pending.attackDamage = Math.max(pending.attackDamage, amount);
            return true;
        }
        // 记录受伤前生命值，便于 RETURN 时计算实际扣血（用于「先攻击后施法」补回）。
        PRE_HEALTH.putIfAbsent(target.getId(), target.getHealth());
        return false;
    }

    /** 在 LivingEntity.hurtServer 返回时调用。 */
    public static void handleHurtReturn(LivingEntity target, DamageSource source, float amount, boolean result) {
        Float before = PRE_HEALTH.remove(target.getId());
        if (before == null || !result) {
            return;
        }
        ServerPlayer caster = playerMeleeAttacker(source);
        if (caster == null) {
            return;
        }
        float hpLost = Math.max(0.0F, before - target.getHealth());
        Key key = new Key(caster.getUUID(), target.getId());
        AttackRecord record = ATTACKS.get(key);
        if (record == null || record.tick != currentTick) {
            record = new AttackRecord(currentTick, target.level().getGameTime());
            ATTACKS.put(key, record);
        }
        record.amount = Math.max(record.amount, amount);
        record.hpLost += hpLost;
    }

    private static ServerPlayer playerMeleeAttacker(DamageSource source) {
        if (!source.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
            return null;
        }
        Entity direct = source.getDirectEntity();
        Entity causing = source.getEntity();
        if (direct instanceof ServerPlayer player && causing == player) {
            return player;
        }
        return null;
    }

    /** 每服务端 tick 结束时结算所有待处理项，并清理同 tick 的临时记录。 */
    public static void tickEnd(MinecraftServer server) {
        if (!PENDING.isEmpty()) {
            List<Pending> list = new ArrayList<>(PENDING.values());
            PENDING.clear();
            for (Pending pending : list) {
                if (pending.tick != currentTick) {
                    continue;
                }
                resolve(pending);
            }
        }
        ATTACKS.entrySet().removeIf(e -> Math.abs(currentTick - e.getValue().tick) > 20);
        PRE_HEALTH.clear();
        long gameNow = server.overworld().getGameTime();
        FLOW_UNTIL.entrySet().removeIf(e -> e.getValue() <= gameNow);
        currentTick++;
    }

    private static void resolve(Pending pending) {
        ServerPlayer caster = pending.caster;
        LivingEntity target = pending.target;
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        boolean blackFlash = pending.attacked && pending.attackDamage > 0.0F;
        double damage = blackFlash
            ? Math.min(MAX_BLACK_FLASH_DAMAGE, Math.pow(pending.attackDamage + 5.0, 2.5))
            : NORMAL_DAMAGE;
        if (blackFlash && SanityTruthVerse.hasVerse(caster, 9)) {
            damage = Math.min(MAX_BLACK_FLASH_DAMAGE, damage * 1.08);
        }

        if (target.isAlive()) {
            Holder<DamageType> holder = level.registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(CURSE_STRIKE_TYPE);
            DamageSource source = new DamageSource(holder, caster, caster);
            if (blackFlash) {
                // 黑闪无视受击间隔；目标对本次伤害源免疫时跳过 trulyHurt，避免其兜底直接改血。
                if (!target.isInvulnerableTo(level, source)) {
                    target.invulnerableTime = 0;
                    resolvingBlackFlash = true;
                    try {
                        Mishap.trulyHurt(target, source, (float) damage);
                    } finally {
                        resolvingBlackFlash = false;
                    }
                    enterFlow(caster, level);
                }
            } else {
                target.hurtServer(level, source, (float) damage);
            }
        }

        double x = target.getX();
        double y = target.getY() + target.getBbHeight() * 0.5;
        double z = target.getZ();
        if (blackFlash) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 36, 0.45, 0.55, 0.45, 0.18);
            level.sendParticles(ParticleTypes.SMOKE, x, y, z, 24, 0.35, 0.45, 0.35, 0.08);
            level.sendParticles(ParticleTypes.CRIT, x, y, z, 20, 0.5, 0.6, 0.5, 0.25);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, x, y, z, 8, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.65F, 1.35F);
            level.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.75F);
            if (caster.isAlive()) {
                caster.sendOverlayMessage(Component.translatable("hexspoon.curse_strike.black_flash"));
            }
        } else {
            level.sendParticles(ParticleTypes.CRIT, x, y, z, 12, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    public static void clear() {
        PENDING.clear();
        ATTACKS.clear();
        PRE_HEALTH.clear();
        FLOW_UNTIL.clear();
        currentTick = 0L;
        resolvingBlackFlash = false;
    }

    // ===== 直接近战回调（供覆写 hurtServer 拦截早退的实体使用，如 Boss 与部件） =====

    /**
     * 不经过 LivingEntity.hurtServer 实现的黑闪近战合并入口。
     * 命中已登记的待结算咒力打击时并入黑闪并返回 true；否则记录挥击供心流窗口查询并返回 false。
     */
    public static boolean handleDirectMelee(LivingEntity logicalTarget, DamageSource source, float amount) {
        ServerPlayer caster = playerMeleeAttacker(source);
        if (caster == null || logicalTarget == null) {
            return false;
        }
        Key key = new Key(caster.getUUID(), logicalTarget.getId());
        Pending pending = PENDING.get(key);
        if (pending != null && pending.tick == currentTick && pending.target == logicalTarget) {
            pending.attacked = true;
            pending.attackDamage = Math.max(pending.attackDamage, amount);
            return true;
        }
        AttackRecord record = ATTACKS.get(key);
        if (record == null) {
            record = new AttackRecord(currentTick, logicalTarget.level().getGameTime());
            ATTACKS.put(key, record);
        }
        record.amount = Math.max(record.amount, amount);
        return false;
    }

    // ===== 心流状态查询 =====

    public static boolean isFlowActive(ServerPlayer player) {
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        if (cfg == null || !cfg.getEnabled() || !cfg.getEnableCurseFlow()) {
            return false;
        }
        long now = player.level().getGameTime();
        return FLOW_UNTIL.getOrDefault(player.getUUID(), 0L) > now;
    }

    public static double getFlowRemainingSeconds(ServerPlayer player) {
        if (!isFlowActive(player)) {
            return 0.0;
        }
        long rem = FLOW_UNTIL.getOrDefault(player.getUUID(), 0L) - player.level().getGameTime();
        return Math.max(0.0, rem / 20.0);
    }

    private static void enterFlow(ServerPlayer caster, ServerLevel level) {
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        if (cfg == null || !cfg.getEnabled() || !cfg.getEnableCurseFlow()) {
            return;
        }
        boolean already = isFlowActive(caster);
        double seconds = cfg.getFlowDurationSeconds()
            + (SanityTruthVerse.hasVerse(caster, 2) ? 6.0 : 0.0);
        long end = level.getGameTime() + Math.round(seconds * 20.0);
        FLOW_UNTIL.put(caster.getUUID(), end);
        if (!already) {
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.5f);
            caster.sendOverlayMessage(Component.translatable("hexspoon.curse_strike.flow_enter"));
        }
    }

    private static long flowWindowTicks() {
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        return cfg != null ? cfg.getFlowWindowTicks() : 5L;
    }

    /** 当前是否正处于黑闪伤害结算调用栈内。 */
    public static boolean isResolvingBlackFlash() {
        return resolvingBlackFlash;
    }
}
