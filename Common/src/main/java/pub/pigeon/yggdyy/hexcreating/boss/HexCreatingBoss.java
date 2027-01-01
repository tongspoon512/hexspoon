package pub.pigeon.yggdyy.hexcreating.boss;

import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField;
import dev.hexspoon.curse.CurseStrikeManager;
import dev.hexspoon.sanity.SanityManager;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * HexCreating Boss「回环之外·Ξ̸Ψ̡Ø̷Ж̢」（{@code hexcreating:overthinking}）。
 * <p>
 * 1200 血、10 tick 受击间隔，只受咒力打击（含黑闪）与爆炸伤害；
 * 血量 800 进入阶段二（思维栈排序解封循环），400 进入阶段三（领域 + 无量空处）。
 * 体型放大 2.5 倍，外观由 {@link HexCreatingBossVisuals} 管理的躯干/眼睛/触手 Display 组合而成，
 * 多碰撞箱部件把伤害统一转发回本体。
 */
public class HexCreatingBoss extends Mob {
    public static final float MAX_HEALTH = 1200.0f;
    public static final float PHASE2_HEALTH = 800.0f;
    public static final float PHASE3_HEALTH = 400.0f;
    public static final int HURT_INTERVAL_TICKS = 10;
    private static final int HOME_RADIUS = 48;
    private static final int PHASE2_RADIUS = 48;
    private static final int PHASE2_VALUE_COUNT = 10;
    private static final int PARTICLE_COLOR = 0xB56BFF;
    private static final double HOVER_HEIGHT = 6.0;

    public enum VoidState {
        COOLDOWN,
        WINDUP,
        OVERLOAD
    }

    private static volatile boolean enabled = false;

    private int phase = 1;
    private int spawnTicks = 0;
    private long lastHurtTick = -1000L;
    private BlockPos homePos = BlockPos.ZERO;
    private long phase2RoundStart = 0L;
    private final int[] phase2Values = new int[PHASE2_VALUE_COUNT];
    private boolean phase2Resolved = false;
    private VoidState voidState = VoidState.COOLDOWN;
    private int voidTimer = 0;
    private double domainX;
    private double domainY;
    private double domainZ;

    private int boltTimer = 20;
    private int teleportTimer = 80;
    private int spikeTimer = 100;
    private int breathTimer = 120;
    private int rayTimer = 140;
    private int slamTimer = 160;
    private int grabTimer = 200;
    private int busyTicks = 0;
    private int transitionTicks = 0;

    // 隐藏成就「无我之境」判定：整场战斗只能承受黑闪伤害
    private boolean tookExplosionDamage = false;
    private boolean tookNonBlackFlashDamage = false;

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(),
        Component.translatable("entity.hexcreating.overthinking"), BossBarColor.PURPLE, BossBarOverlay.PROGRESS);
    private final List<HexCreatingBossCombat.Bolt> bolts = new ArrayList<>();
    private final List<HexCreatingBossCombat.Spike> spikes = new ArrayList<>();
    private final HexCreatingBossVisuals visuals = new HexCreatingBossVisuals();
    private final HexCreatingBossAttacks attacks = new HexCreatingBossAttacks();
    private final HexCreatingBossAnchors anchors = new HexCreatingBossAnchors();
    private boolean visualsSpawned = false;
    private boolean lootDropped = false;
    // 仅允许 Boss 自身受击/指令流程改血，拦截 Mishap.trulyHurt 等绕过受击流程的直接 setHealth。
    private boolean internalHealthChange = false;

    public HexCreatingBoss(net.minecraft.world.entity.EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setPersistenceRequired();
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HexCreatingBossEntities.createAttributes();
    }

    public void setHome(BlockPos pos) {
        this.homePos = pos;
    }

    public void setSpawnTicks(int ticks) {
        this.spawnTicks = Math.max(0, ticks);
    }

    public List<HexCreatingBossCombat.Bolt> getBolts() {
        return bolts;
    }

    public List<HexCreatingBossCombat.Spike> getSpikes() {
        return spikes;
    }

    public int getPhase() {
        return phase;
    }

    public HexCreatingBossVisuals getVisuals() {
        return visuals;
    }

    /** 悬浮基准高度：补偿放大后的模型与加长触手，避免触手插进地面。 */
    public double hoverBaseY(long now) {
        return homePos.getY() + HOVER_HEIGHT + Math.sin(now * 0.06) * 0.6;
    }

    @Override
    protected void registerGoals() {
        // 所有行为均由 tick 逻辑驱动
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void travel(Vec3 travelInput) {
        // Boss 位移完全由自身逻辑平滑驱动，屏蔽原版 LivingEntity.travel 的摩擦/寻路物理以免叠加抖动。
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // ===== 伤害规则 =====

    public boolean isBossImmuneTo(ServerLevel level, DamageSource source) {
        if (isDeadOrDying()) {
            return true;
        }
        if (spawnTicks > 0) {
            return true;
        }
        long now = level.getGameTime();
        if (now - lastHurtTick < HURT_INTERVAL_TICKS) {
            return true;
        }
        if (phase == 2 && (!phase2Resolved
            || now - phase2RoundStart >= HexCreatingBossDifficulty.PHASE2_ROUND_TICKS)) {
            return true;
        }
        return !isAllowedDamage(source);
    }

    private static boolean isAllowedDamage(DamageSource source) {
        return source.is(CurseStrikeManager.CURSE_STRIKE_TYPE)
            || source.is(DamageTypeTags.IS_EXPLOSION)
            || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isBossImmuneTo(level, source) || super.isInvulnerableTo(level, source);
    }

    @Override
    public void setHealth(float health) {
        // 挡住 Mishap.trulyHurt 兜底等不经过 hurtServer 的直接扣血；正常受伤与 /kill 会打开 internalHealthChange。
        if (!internalHealthChange && health < getHealth()) {
            return;
        }
        super.setHealth(health);
    }

    @Override
    public void kill(ServerLevel level) {
        internalHealthChange = true;
        try {
            super.kill(level);
        } finally {
            internalHealthChange = false;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (CurseStrikeManager.handleDirectMelee(this, source, amount)) {
            return true;
        }
        if (isBossImmuneTo(level, source)) {
            return false;
        }
        float floor = phase == 1 ? PHASE2_HEALTH : phase == 2 ? PHASE3_HEALTH : 0.0f;
        if (getHealth() - amount < floor) {
            amount = Math.max(0.0f, getHealth() - floor);
        }
        if (amount <= 0.0f) {
            return false;
        }
        int previousInvuln = invulnerableTime;
        invulnerableTime = 0;
        boolean ok;
        internalHealthChange = true;
        try {
            ok = super.hurtServer(level, source, amount);
        } finally {
            internalHealthChange = false;
        }
        invulnerableTime = ok ? HURT_INTERVAL_TICKS : Math.max(previousInvuln, HURT_INTERVAL_TICKS);
        if (ok) {
            lastHurtTick = level.getGameTime();
            recordAchievementDamage(source);
            // 触手包抄期间 Boss 受到任何有效伤害都会松脱并短暂硬直
            if (attacks.isGrabbing()) {
                attacks.releaseGrab(level, true);
                visuals.clearLash();
                busyTicks = Math.max(busyTicks, 20);
            }
            if (!isDeadOrDying()) {
                updateBossBar(level);
                checkPhaseTransition(level);
            }
        }
        return ok;
    }

    /** 记录本场战斗是否被非黑闪伤害（爆炸 / 普通咒力打击 / 指令等）命中，用于「无我之境」成就。 */
    private void recordAchievementDamage(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            tookExplosionDamage = true;
        } else if (!(source.is(CurseStrikeManager.CURSE_STRIKE_TYPE)
            && CurseStrikeManager.isResolvingBlackFlash())) {
            tookNonBlackFlashDamage = true;
        }
    }

    private void checkPhaseTransition(ServerLevel level) {
        if (phase == 1 && getHealth() <= PHASE2_HEALTH) {
            enterPhase2(level);
        } else if (phase == 2 && getHealth() <= PHASE3_HEALTH) {
            enterPhase3(level);
        }
    }

    @Override
    public void die(DamageSource source) {
        for (Entity passenger : new ArrayList<>(getPassengers())) {
            passenger.discard();
        }
        super.die(source);
        if (level() instanceof ServerLevel level) {
            grantNoSelfAdvancementIfEligible(level, source);
            if (!lootDropped) {
                lootDropped = true;
                HexCreatingBossLoot.dropAll(level, position());
                broadcast(level, Component.translatable("hexcreating.boss.death"));
                level.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 2.0f, 0.5f);
            }
        }
        cleanup();
    }

    /** 全程只承受黑闪伤害并以黑闪击杀时，给击杀者授予隐藏进度「无我之境」。 */
    private void grantNoSelfAdvancementIfEligible(ServerLevel level, DamageSource source) {
        if (tookExplosionDamage || tookNonBlackFlashDamage || !CurseStrikeManager.isResolvingBlackFlash()) {
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder holder = server.getAdvancements()
            .get(Identifier.fromNamespaceAndPath("hexcreating", "no_self"));
        if (holder != null) {
            player.getAdvancements().award(holder, "grant");
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide()) {
            for (Entity passenger : new ArrayList<>(getPassengers())) {
                passenger.discard();
            }
            cleanup();
        }
        super.remove(reason);
    }

    private void cleanup() {
        bossBar.removeAllPlayers();
        if (level() instanceof ServerLevel serverLevel) {
            HexCreatingBossCombat.clearBoltDisplays(serverLevel, bolts);
            attacks.clearAll(serverLevel, this);
        }
        bolts.clear();
        spikes.clear();
        anchors.discard();
        visuals.discard();
    }

    // ===== 存档 =====

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("phase", phase);
        output.putInt("spawn_ticks", spawnTicks);
        output.putLong("last_hurt_tick", lastHurtTick);
        output.putInt("home_x", homePos.getX());
        output.putInt("home_y", homePos.getY());
        output.putInt("home_z", homePos.getZ());
        output.putLong("phase2_round_start", phase2RoundStart);
        output.putIntArray("phase2_values", phase2Values);
        output.putBoolean("phase2_resolved", phase2Resolved);
        output.putString("void_state", voidState.name());
        output.putInt("void_timer", voidTimer);
        output.putDouble("domain_x", domainX);
        output.putDouble("domain_y", domainY);
        output.putDouble("domain_z", domainZ);
        output.putInt("bolt_timer", boltTimer);
        output.putInt("teleport_timer", teleportTimer);
        output.putInt("spike_timer", spikeTimer);
        output.putInt("breath_timer", breathTimer);
        output.putInt("ray_timer", rayTimer);
        output.putInt("slam_timer", slamTimer);
        output.putInt("grab_timer", grabTimer);
        output.putInt("busy_ticks", busyTicks);
        output.putInt("transition_ticks", transitionTicks);
        output.putBoolean("took_explosion_damage", tookExplosionDamage);
        output.putBoolean("took_non_black_flash_damage", tookNonBlackFlashDamage);
        anchors.save(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        phase = Math.max(1, Math.min(3, input.getIntOr("phase", 1)));
        spawnTicks = input.getIntOr("spawn_ticks", 0);
        lastHurtTick = input.getLongOr("last_hurt_tick", -1000L);
        if (input.getInt("home_x").isPresent()) {
            homePos = new BlockPos(input.getIntOr("home_x", 0),
                input.getIntOr("home_y", 64), input.getIntOr("home_z", 0));
        } else {
            homePos = blockPosition();
        }
        phase2RoundStart = input.getLongOr("phase2_round_start", 0L);
        int[] values = input.getIntArray("phase2_values").orElse(null);
        if (values != null && values.length == PHASE2_VALUE_COUNT) {
            System.arraycopy(values, 0, phase2Values, 0, PHASE2_VALUE_COUNT);
        }
        phase2Resolved = input.getBooleanOr("phase2_resolved", false);
        try {
            voidState = VoidState.valueOf(input.getStringOr("void_state", "COOLDOWN"));
        } catch (IllegalArgumentException e) {
            voidState = VoidState.COOLDOWN;
        }
        voidTimer = input.getIntOr("void_timer", 0);
        domainX = input.getDoubleOr("domain_x", getX());
        domainY = input.getDoubleOr("domain_y", getY());
        domainZ = input.getDoubleOr("domain_z", getZ());
        boltTimer = input.getIntOr("bolt_timer", 20);
        teleportTimer = input.getIntOr("teleport_timer", 80);
        spikeTimer = input.getIntOr("spike_timer", 100);
        breathTimer = input.getIntOr("breath_timer", 120);
        rayTimer = input.getIntOr("ray_timer", 140);
        slamTimer = input.getIntOr("slam_timer", 160);
        grabTimer = input.getIntOr("grab_timer", 200);
        busyTicks = input.getIntOr("busy_ticks", 0);
        transitionTicks = input.getIntOr("transition_ticks", 0);
        tookExplosionDamage = input.getBooleanOr("took_explosion_damage", false);
        tookNonBlackFlashDamage = input.getBooleanOr("took_non_black_flash_damage", false);
        anchors.load(input);
    }

    // ===== 主循环 =====

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        ServerLevel level = (ServerLevel) level();
        long now = level.getGameTime();

        if (spawnTicks > 0) {
            spawnTicks--;
            if ((spawnTicks & 1) == 0) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 8, 1.2, 1.6, 1.2, 0.05);
                level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.2f),
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 10, 1.0, 1.4, 1.0, 0.02);
            }
            if (spawnTicks == 0) {
                level.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0f, 0.8f);
                level.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.0f, 1.0f);
            }
            ensureVisuals(level);
            visuals.tick(this, level, now);
            updateBossBar(level);
            return;
        }

        ensureVisuals(level);
        if (now % 20L == 0L) {
            updateBossBar(level);
        }
        if (transitionTicks > 0) {
            transitionTicks--;
        }
        if (busyTicks > 0) {
            busyTicks--;
        }

        switch (phase) {
            case 1 -> tickPhase1(level, now);
            case 2 -> tickPhase2(level, now);
            case 3 -> tickPhase3(level, now);
            default -> {
            }
        }
        HexCreatingBossCombat.tickBolts(this, level, bolts);
        HexCreatingBossCombat.tickSpikes(this, level, spikes);
        attacks.tickAll(this, level, now);
        // 在本 tick 全部移动/攻击位移结算完后再刷新外观与部件位置，保证碰撞箱与模型同步
        visuals.tick(this, level, now);
    }

    /** 阶段一、二共用的悬浮跟随移动（撞地硬直期间由攻击逻辑接管 Y 轴）。 */
    private void tickHoverMovement(ServerLevel level, long now, ServerPlayer target) {
        if (attacks.isSlamActive() || busyTicks > 0) {
            return;
        }
        double baseHoverY = hoverBaseY(now);
        double nextX = getX();
        double nextZ = getZ();
        if (target != null) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            if (horizDist > 0.001) {
                float targetYaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                setYRot(Mth.approachDegrees(getYRot(), targetYaw, 6.0f));
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
            }
            if (horizDist > 10.0) {
                double step = Math.min(0.09, (horizDist - 10.0) * 0.02);
                nextX += dx / horizDist * step;
                nextZ += dz / horizDist * step;
                double hx = nextX - (homePos.getX() + 0.5);
                double hz = nextZ - (homePos.getZ() + 0.5);
                if (hx * hx + hz * hz > (double) HOME_RADIUS * HOME_RADIUS) {
                    nextX = getX();
                    nextZ = getZ();
                }
            }
        }
        double nextY = getY() + (baseHoverY - getY()) * 0.06;
        if (nextX != getX() || nextY != getY() || nextZ != getZ()) {
            setPos(nextX, nextY, nextZ);
        }
    }

    private void tickPhase1(ServerLevel level, long now) {
        ServerPlayer target = findNearestPlayer(level, 64.0);
        tickHoverMovement(level, now, target);
        boolean canAct = !attacks.isSlamActive() && busyTicks <= 0 && transitionTicks <= 0;
        if (canAct) {
            if (--boltTimer <= 0) {
                boltTimer = 40;
                if (target != null) {
                    int count = HexCreatingBossDifficulty.phase1BoltCount(level.getDifficulty());
                    double speedMult = HexCreatingBossDifficulty.boltSpeedMultiplier(level.getDifficulty());
                    for (int i = 0; i < count; i++) {
                        double yaw = count == 1 ? 0.0 : (i - (count - 1) / 2.0) * 12.0;
                        HexCreatingBossCombat.spawnBolt(this, level, target, speedMult, yaw);
                    }
                }
            }
            if (--teleportTimer <= 0) {
                teleportTimer = 200;
                if (target != null) {
                    teleportNearPlayer(level, target);
                }
            }
            if (breathTimer > 0) {
                breathTimer--;
            } else if (target != null && attacks.startBreathPool(this, level, target)) {
                breathTimer = HexCreatingBossDifficulty.breathPoolInterval(level.getDifficulty());
            }
        }
        if (getHealth() <= PHASE2_HEALTH) {
            enterPhase2(level);
        }
    }

    private void enterPhase2(ServerLevel level) {
        phase = 2;
        voidState = VoidState.COOLDOWN;
        voidTimer = 0;
        spikes.clear();
        attacks.clearAll(level, this);
        visuals.clearLash();
        busyTicks = 30;
        transitionTicks = 30;
        boltTimer = 40;
        breathTimer = 100;
        slamTimer = 160;
        rayTimer = 140;
        level.playSound(null, getX(), getY(), getZ(),
            SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5f, 0.7f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL,
            getX(), getY() + getBbHeight() * 0.5, getZ(), 48, 1.5, 1.8, 1.5, 0.1);
        level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.6f),
            getX(), getY() + getBbHeight() * 0.5, getZ(), 36, 1.2, 1.5, 1.2, 0.08);
        startPhase2Round(level, level.getGameTime());
    }

    private void tickPhase2(ServerLevel level, long now) {
        if (now % 10L == 0L) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                getX(), getY() + getBbHeight() * 0.5, getZ(), 6, 1.0, 1.4, 1.0, 0.03);
            level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.2f),
                getX(), getY() + getBbHeight() * 0.5, getZ(), 6, 0.9, 1.3, 0.9, 0.02);
        }
        if (now - phase2RoundStart >= HexCreatingBossDifficulty.PHASE2_ROUND_TICKS
            && getHealth() > PHASE3_HEALTH) {
            startPhase2Round(level, now);
            broadcast(level, Component.translatable("hexcreating.boss.phase2.fail"));
        }
        if (!phase2Resolved && now % 5L == 0L) {
            for (ServerPlayer player : nearbyPlayers(level, PHASE2_RADIUS)) {
                if (HexCreatingBossCombat.isTopListSorted(player, phase2Values)) {
                    phase2Resolved = true;
                    broadcast(level, Component.translatable("hexcreating.boss.phase2.unlocked"));
                    level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.5f),
                        getX(), getY() + getBbHeight() * 0.5, getZ(), 48, 1.5, 1.8, 1.5, 0.1);
                    break;
                }
            }
        }
        ServerPlayer target = findNearestPlayer(level, 64.0);
        tickHoverMovement(level, now, target);
        boolean canAct = !attacks.isSlamActive() && busyTicks <= 0 && transitionTicks <= 0;
        if (canAct) {
            if (--boltTimer <= 0) {
                boltTimer = 60;
                if (target != null) {
                    int count = HexCreatingBossDifficulty.phase1BoltCount(level.getDifficulty());
                    double speedMult = HexCreatingBossDifficulty.boltSpeedMultiplier(level.getDifficulty());
                    for (int i = 0; i < count; i++) {
                        double yaw = count == 1 ? 0.0 : (i - (count - 1) / 2.0) * 12.0;
                        HexCreatingBossCombat.spawnBolt(this, level, target, speedMult, yaw);
                    }
                }
            }
            if (breathTimer > 0) {
                breathTimer--;
            } else if (target != null && attacks.startBreathPool(this, level, target)) {
                breathTimer = HexCreatingBossDifficulty.breathPoolInterval(level.getDifficulty());
            }
            if (rayTimer > 0) {
                rayTimer--;
            } else if (target != null && attacks.startRay(this, level, target)) {
                rayTimer = HexCreatingBossDifficulty.rayCooldown(level.getDifficulty());
            }
            if (slamTimer > 0) {
                slamTimer--;
            } else if (attacks.startSlam(this, level)) {
                slamTimer = HexCreatingBossDifficulty.slamCooldown(level.getDifficulty());
            }
        }
        if (getHealth() <= PHASE3_HEALTH) {
            enterPhase3(level);
        }
    }

    private void startPhase2Round(ServerLevel level, long now) {
        phase2RoundStart = now;
        phase2Resolved = false;
        for (int i = 0; i < phase2Values.length; i++) {
            phase2Values[i] = level.getRandom().nextInt(256);
        }
        boolean pushed = false;
        boolean tooLarge = false;
        for (ServerPlayer player : nearbyPlayers(level, PHASE2_RADIUS)) {
            if (!HexCreatingBossCombat.pushSortList(player, phase2Values)) {
                tooLarge = true;
                continue;
            }
            pushed = true;
            player.sendOverlayMessage(Component.translatable("hexcreating.boss.phase2.push"));
        }
        if (tooLarge) {
            // 栈过大：本轮放弃压入并重置计时，不破坏玩家原栈
            phase2RoundStart = now;
        } else if (!pushed) {
            // 附近没有玩家：稍后重试，避免无人在场时永远卡在不可攻击状态
            phase2RoundStart = now - HexCreatingBossDifficulty.PHASE2_ROUND_TICKS + 20L;
        }
    }

    private void enterPhase3(ServerLevel level) {
        phase = 3;
        voidState = VoidState.COOLDOWN;
        voidTimer = 200;
        domainX = getX();
        domainY = getY();
        domainZ = getZ();
        attacks.clearAll(level, this);
        visuals.clearLash();
        busyTicks = 30;
        transitionTicks = 30;
        boltTimer = 40;
        spikeTimer = 100;
        breathTimer = 100;
        rayTimer = 140;
        grabTimer = 200;
        level.playSound(null, getX(), getY(), getZ(),
            SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0f, 0.5f);
        level.playSound(null, getX(), getY(), getZ(),
            SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.5f, 0.6f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL,
            getX(), getY() + getBbHeight() * 0.5, getZ(), 64, 2.0, 2.4, 2.0, 0.15);
        level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.8f),
            getX(), getY() + getBbHeight() * 0.5, getZ(), 48, 1.6, 2.0, 1.6, 0.1);
        anchors.spawn(level, this, HexCreatingBossDifficulty.domainRadius(level.getDifficulty()));
        broadcast(level, Component.translatable("hexcreating.boss.anchor.appear"));
    }

    private void tickPhase3(ServerLevel level, long now) {
        domainX = getX();
        domainY = getY();
        domainZ = getZ();
        Vec3 center = new Vec3(domainX, domainY + getBbHeight() * 0.5, domainZ);
        int radius = HexCreatingBossDifficulty.domainRadius(level.getDifficulty());

        if (now % 10L == 0L) {
            HexCreatingBossDomain.emitBoundaryParticles(level, center, radius,
                voidState == VoidState.WINDUP);
        }
        if (now % 20L == 0L) {
            HexCreatingBossDomain.drainSanity(level, center, radius, anchors.domainDrainMultiplier());
        }
        anchors.tick(level, this);

        ServerPlayer target = findNearestPlayer(level, 64.0);
        if (voidState == VoidState.WINDUP) {
            if (attacks.isGrabActive()) {
                attacks.releaseGrab(level, false);
                visuals.clearLash();
            }
            if (now % 4L == 0L) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 24, 2.5, 2.5, 2.5, 0.25);
                level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.6f),
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 16, 2.0, 2.0, 2.0, 0.1);
            }
        } else if (voidState == VoidState.OVERLOAD) {
            if (attacks.isGrabActive()) {
                attacks.releaseGrab(level, false);
                visuals.clearLash();
            }
            if (now % 4L == 0L) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 12, 1.2, 1.5, 1.2, 0.08);
                level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.4f),
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 8, 1.0, 1.2, 1.0, 0.05);
            }
        } else if (busyTicks <= 0 && transitionTicks <= 0) {
            if (--boltTimer <= 0) {
                boltTimer = 60;
                if (target != null) {
                    int count = HexCreatingBossDifficulty.phase3BoltCount(level.getDifficulty());
                    double speedMult = HexCreatingBossDifficulty.boltSpeedMultiplier(level.getDifficulty());
                    for (int i = 0; i < count; i++) {
                        double yaw = count == 1 ? 0.0 : (i - (count - 1) / 2.0) * 12.0;
                        HexCreatingBossCombat.spawnBolt(this, level, target, speedMult, yaw);
                    }
                }
            }
            if (--spikeTimer <= 0) {
                spikeTimer = 120;
                if (target != null) {
                    spikes.add(new HexCreatingBossCombat.Spike(target.position(), 24));
                }
            }
            if (breathTimer > 0) {
                breathTimer--;
            } else if (target != null && attacks.startBreathPool(this, level, target)) {
                breathTimer = HexCreatingBossDifficulty.breathPoolInterval(level.getDifficulty());
            }
            if (rayTimer > 0) {
                rayTimer--;
            } else if (target != null && attacks.startRay(this, level, target)) {
                rayTimer = HexCreatingBossDifficulty.rayCooldown(level.getDifficulty());
            }
            if (!attacks.isGrabActive()) {
                if (grabTimer > 0) {
                    grabTimer--;
                } else if (target != null && attacks.startGrab(this, level, target)) {
                    grabTimer = HexCreatingBossDifficulty.grabCooldown(level.getDifficulty());
                }
            }
        }

        if (voidTimer > 0) {
            voidTimer--;
        }
        if (voidTimer <= 0) {
            switch (voidState) {
                case COOLDOWN -> {
                    voidState = VoidState.WINDUP;
                    voidTimer = HexCreatingBossDifficulty.windupTicks(level.getDifficulty());
                    broadcast(level, Component.translatable("hexcreating.boss.phase3.windup"));
                    level.playSound(null, getX(), getY(), getZ(),
                        SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2.0f, 0.8f);
                }
                case WINDUP -> {
                    int baseLockTicks = HexCreatingBossDifficulty.voidLockSeconds(level.getDifficulty()) * 20;
                    double lockMult = anchors.voidLockMultiplier();
                    for (ServerPlayer player : nearbyPlayers(level, radius)) {
                        if (anchors.isProtectedByAnchor(player.position())) {
                            SanityManager.applyVoidSanityOnly(level, player, 0.3);
                            player.sendOverlayMessage(Component.translatable("hexcreating.boss.anchor.barrier_save"));
                            level.sendParticles(ParticleTypes.END_ROD,
                                player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.5, 0.6, 0.5, 0.02);
                        } else {
                            int adjusted = Math.max(1, (int) Math.round(baseLockTicks * lockMult));
                            InfinityVoidField.INSTANCE.applyPlayerLockTicks(level, player, adjusted);
                        }
                    }
                    broadcast(level, Component.translatable("hexcreating.boss.phase3.domain"));
                    level.playSound(null, getX(), getY(), getZ(),
                        SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0f, 0.7f);
                    level.sendParticles(ParticleTypes.SONIC_BOOM,
                        getX(), getY() + getBbHeight() * 0.5, getZ(), 8, 1.5, 1.5, 1.5, 0.1);
                    voidState = VoidState.OVERLOAD;
                    voidTimer = HexCreatingBossDifficulty.OVERLOAD_TICKS;
                }
                case OVERLOAD -> {
                    voidState = VoidState.COOLDOWN;
                    voidTimer = HexCreatingBossDifficulty.COOLDOWN_TICKS;
                }
                default -> {
                    voidState = VoidState.COOLDOWN;
                    voidTimer = HexCreatingBossDifficulty.COOLDOWN_TICKS;
                }
            }
        }
    }

    // ===== 辅助 =====

    private List<ServerPlayer> nearbyPlayers(ServerLevel level, double radius) {
        List<ServerPlayer> result = new ArrayList<>();
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                continue;
            }
            if (player.distanceToSqr(this) <= radiusSqr) {
                result.add(player);
            }
        }
        return result;
    }

    private ServerPlayer findNearestPlayer(ServerLevel level, double radius) {
        ServerPlayer best = null;
        double bestDist = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                continue;
            }
            double dist = player.distanceToSqr(this);
            if (dist <= bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    void broadcast(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) <= 64.0 * 64.0) {
                player.sendOverlayMessage(message);
            }
        }
    }

    private void teleportNearPlayer(ServerLevel level, ServerPlayer target) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
            double x = target.getX() + Math.cos(angle) * 8.0;
            double z = target.getZ() + Math.sin(angle) * 8.0;
            int baseY = (int) Math.floor(target.getY());
            for (int dy = 2; dy >= -4; dy--) {
                int bx = (int) Math.floor(x);
                int by = baseY + dy;
                int bz = (int) Math.floor(z);
                if (!withinHome(bx, by, bz)) {
                    continue;
                }
                BlockPos pos = new BlockPos(bx, by, bz);
                if (!isTeleportSpot(level, pos)) {
                    continue;
                }
                level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    getX(), getY() + getBbHeight() * 0.5, getZ(), 24, 1.0, 1.5, 1.0, 0.1);
                level.playSound(null, getX(), getY() + 1.5, getZ(),
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.4f, 0.75f);
                setPos(bx + 0.5, by + 5.0, bz + 0.5);
                level.playSound(null, bx + 0.5, by + 6.5, bz + 0.5,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.4f, 0.75f);
                level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.4f),
                    bx + 0.5, by + 5.0 + getBbHeight() * 0.5, bz + 0.5, 24, 1.0, 1.5, 1.0, 0.1);
                return;
            }
        }
    }

    private boolean withinHome(int x, int y, int z) {
        double dx = x - homePos.getX();
        double dy = y - homePos.getY();
        double dz = z - homePos.getZ();
        return dx * dx + dy * dy + dz * dz <= (double) HOME_RADIUS * HOME_RADIUS;
    }

    private static boolean isTeleportSpot(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above(6))) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        if (below.isAir() || !below.isSolid() || !below.getFluidState().isEmpty()) {
            return false;
        }
        for (int dy = 0; dy <= 6; dy++) {
            if (!level.getBlockState(pos.above(dy)).isAir()) {
                return false;
            }
        }
        return true;
    }

    private void updateBossBar(ServerLevel level) {
        bossBar.setName(getDisplayName());
        bossBar.setProgress(Math.max(0.0f, Math.min(1.0f, getHealth() / getMaxHealth())));
        double rangeSqr = 64.0 * 64.0;
        for (ServerPlayer player : level.players()) {
            boolean near = player.isAlive() && player.level() == level
                && player.distanceToSqr(this) <= rangeSqr;
            if (near && !bossBar.getPlayers().contains(player)) {
                bossBar.addPlayer(player);
            } else if (!near && bossBar.getPlayers().contains(player)) {
                bossBar.removePlayer(player);
            }
        }
    }

    // ===== 外观（委托 HexCreatingBossVisuals） =====

    private void ensureVisuals(ServerLevel level) {
        if (visualsSpawned) {
            return;
        }
        visualsSpawned = true;
        visuals.ensure(this, level);
    }
}
