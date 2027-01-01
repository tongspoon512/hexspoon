package dev.hexspoon.config;

import me.shedaniel.autoconfig.annotation.ConfigEntry;

import java.util.Set;

/**
 * 理智值系统的服务端配置。
 * <p>
 * 整个理智系统的数值、开关、表现强度与 HUD 布局都放在 {@code config/hexspoon/server.json} 的
 * {@code sanity} 节点下（配置界面「服务端 → 理智值系统」折叠子组）。
 * 客户端运行期间不读取本地这份配置，而是通过 {@code MsgSanitySyncS2C} 同步包接收服务端快照，
 * 以保证远程联机时客户端能显示服务端设定。
 */
@SuppressWarnings({"FieldMayBeFinal", "FieldCanBeLocal"})
public class SanityServerConfig {
    private static final Set<String> DEATH_MODES = Set.of("restore_fraction", "keep", "full");
    private static final Set<String> HUD_ANCHORS = Set.of("right_middle", "right_lower", "right_upper");
    private static final Set<String> HUD_NUMBER_FORMATS = Set.of("value", "percent");

    // ===== 总开关与上限 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enabled = true;
    @ConfigEntry.Gui.Tooltip
    private double maxValue = 100.0;
    @ConfigEntry.Gui.Tooltip
    private double hysteresisMargin = 3.0;

    // ===== 失神（屏障漏开） =====
    @ConfigEntry.Gui.Tooltip
    private double breachThreshold = 15.0;
    @ConfigEntry.Gui.Tooltip
    private double breachRestoreValue = 20.0;
    @ConfigEntry.Gui.Tooltip
    private double breachLockSeconds = 8.0;
    @ConfigEntry.Gui.Tooltip
    private double breachReentryGraceSeconds = 10.0;
    @ConfigEntry.Gui.Tooltip
    private double lockedRegenMultiplier = 0.5;

    // ===== 死亡处理 =====
    @ConfigEntry.Gui.Tooltip
    private String deathSanityMode = "restore_fraction";
    @ConfigEntry.Gui.Tooltip
    private double deathRestoreFraction = 0.75;

    // ===== 过载施法 =====
    @ConfigEntry.Gui.Tooltip
    private double overcastHealthToSanity = 1.2;
    @ConfigEntry.Gui.Tooltip
    private double fracturedOvercastSanityMultiplier = 1.15;

    // ===== 施法事故 =====
    @ConfigEntry.Gui.Tooltip
    private double mishapSanityCost = 2.0;
    @ConfigEntry.Gui.Tooltip
    private double mishapMaxPerSecond = 4.0;
    @ConfigEntry.Gui.Tooltip
    private double mishapBurstCap = 8.0;
    @ConfigEntry.Gui.Tooltip
    private boolean mishapIgnoreDisallowed = true;

    // ===== 领域 =====
    @ConfigEntry.Gui.Tooltip
    private double enemyDomainDrainPerSecond = 0.8;
    @ConfigEntry.Gui.Tooltip
    private double domainExitGraceSeconds = 5.0;
    @ConfigEntry.Gui.Tooltip
    private double domainDispelledSanityCost = 12.0;
    @ConfigEntry.Gui.Tooltip
    private double domainDispelMaxPerSecond = 24.0;

    // ===== 无量空处 =====
    @ConfigEntry.Gui.Tooltip
    private double infiniteVoidHitSanity = 30.0;
    @ConfigEntry.Gui.Tooltip
    private double infiniteVoidDrainPerSecond = 0.5;
    @ConfigEntry.Gui.Tooltip
    private double voidExtraLockThreshold = 40.0;
    @ConfigEntry.Gui.Tooltip
    private double voidMaxExtraLockSeconds = 10.0;
    @ConfigEntry.Gui.Tooltip
    private double voidExtraLockPerMissingPoint = 0.4;

    // ===== 其他法术 =====
    @ConfigEntry.Gui.Tooltip
    private double idleTransfigurationSanityCost = 5.0;
    @ConfigEntry.Gui.Tooltip
    private double mindEnvScheduleSanityCost = 1.0;

    // ===== 恢复 =====
    @ConfigEntry.Gui.Tooltip
    private double naturalRegenPerSecond = 0.2;
    @ConfigEntry.Gui.Tooltip
    private double crystalAuraRadius = 4.0;
    @ConfigEntry.Gui.Tooltip
    private double crystalAuraRegenMultiplier = 2.0;
    @ConfigEntry.Gui.Tooltip
    private double amethystDustRestore = 6.0;
    @ConfigEntry.Gui.Tooltip
    private double amethystShardRestore = 15.0;
    @ConfigEntry.Gui.Tooltip
    private double crystalCalmCooldownSeconds = 6.0;
    @ConfigEntry.Gui.Tooltip
    private double sleepRestoreFraction = 0.75;
    @ConfigEntry.Gui.Tooltip
    private boolean sanityAffectsCreative = false;

    // ===== 二期：濒裂狂喜 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableFracturedDiscount = true;
    @ConfigEntry.Gui.Tooltip
    private double fracturedMediaCostMultiplier = 0.3;
    @ConfigEntry.Gui.Tooltip
    private double fracturedRegenMultiplier = 0.5;

    // ===== 二期：梦魇实体 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableNightmares = true;
    @ConfigEntry.Gui.Tooltip
    private double nightmareTouchSanityCost = 2.0;
    @ConfigEntry.Gui.Tooltip
    private double nightmareSpawnCooldownSeconds = 40.0;
    @ConfigEntry.Gui.Tooltip
    private double nightmareManifestThreshold = 25.0;
    @ConfigEntry.Gui.Tooltip
    private double manifestTouchSanityCost = 8.0;
    @ConfigEntry.Gui.Tooltip
    private double heartCalmSanityRestore = 6.0;
    @ConfigEntry.Gui.Tooltip
    private double breachNightmareSanityRestore = 8.0;
    @ConfigEntry.Gui.Tooltip
    private double manifestKillSanityRestore = 12.0;
    @ConfigEntry.Gui.Tooltip
    private boolean nightmareDropResidueEnabled = true;
    @ConfigEntry.Gui.Tooltip
    private double nightmareRestoreCapPerMinute = 60.0;

    // ===== 二期：精神冲击 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enablePsychicShock = true;
    @ConfigEntry.Gui.Tooltip
    private double psychicShockSelfSanityCost = 3.0;
    @ConfigEntry.Gui.Tooltip
    private double psychicShockTargetSanityDamage = 15.0;
    @ConfigEntry.Gui.Tooltip
    private double psychicShockResilienceSeconds = 10.0;
    @ConfigEntry.Gui.Tooltip
    private double psychicShockResilienceMultiplier = 0.25;

    // ===== 二期：屏障护盾（简易领域） =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableBarrierShield = true;
    @ConfigEntry.Gui.Tooltip
    private double barrierShieldDurationSeconds = 30.0;
    @ConfigEntry.Gui.Tooltip
    private double barrierShieldDurability = 30.0;
    @ConfigEntry.Gui.Tooltip
    private double barrierShieldDomainDrainReduction = 0.75;
    @ConfigEntry.Gui.Tooltip
    private double barrierShieldVoidLockReduction = 0.4;
    @ConfigEntry.Gui.Tooltip
    private double barrierShieldVoidHitShieldShare = 0.5;

    // ===== 燃思与反转术式 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableSanityBurn = true;
    @ConfigEntry.Gui.Tooltip
    private double burnDustPerSanity = 2.0;
    @ConfigEntry.Gui.Tooltip
    private double burnSanityFloor = 16.0;
    @ConfigEntry.Gui.Tooltip
    private double reversalMaxConvert = 40.0;
    @ConfigEntry.Gui.Tooltip
    private double reversalSanityToHealth = 0.35;
    @ConfigEntry.Gui.Tooltip
    private double reversalHealthPerSanity = 0.5;

    // ===== 黑闪心流 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableCurseFlow = true;
    @ConfigEntry.Gui.Tooltip
    private double flowDurationSeconds = 20.0;
    @ConfigEntry.Gui.Tooltip
    private int flowWindowTicks = 5;
    @ConfigEntry.Gui.Tooltip
    private double flowMediaCostMultiplier = 0.85;
    @ConfigEntry.Gui.Tooltip
    private double flowSanityRegenMultiplier = 1.5;

    // ===== 真理之册页参悟与词条 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableTruthVerses = true;
    @ConfigEntry.Gui.Tooltip
    private double truthSanityBonusPerPage = 2.0;
    @ConfigEntry.Gui.Tooltip
    private double truthSanityBonusCap = 30.0;

    // ===== 二期：消耗品 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableSoulElixir = true;
    @ConfigEntry.Gui.Tooltip
    private double soulElixirRestore = 40.0;
    @ConfigEntry.Gui.Tooltip
    private double soulElixirVulnerabilitySeconds = 120.0;
    @ConfigEntry.Gui.Tooltip
    private double soulElixirVulnerabilityMultiplier = 1.5;
    @ConfigEntry.Gui.Tooltip
    private boolean enableCalmingPotion = true;
    @ConfigEntry.Gui.Tooltip
    private double calmingPotionDurationSeconds = 30.0;
    @ConfigEntry.Gui.Tooltip
    private double calmingPotionRegenMultiplier = 2.0;

    // ===== 二期：梦境低语 =====
    @ConfigEntry.Gui.Tooltip
    private boolean enableDreamWhisper = true;
    @ConfigEntry.Gui.Tooltip
    private double dreamWhisperThreshold = 70.0;
    @ConfigEntry.Gui.Tooltip
    private double dreamWhisperChance = 0.25;

    // ===== HUD 表现（服务端下发） =====
    @ConfigEntry.Gui.Tooltip
    private boolean sanityHudEnabled = true;
    @ConfigEntry.Gui.Tooltip
    private String sanityHudAnchor = "right_middle";
    @ConfigEntry.Gui.Tooltip
    private int sanityHudBarWidth = 8;
    @ConfigEntry.Gui.Tooltip
    private int sanityHudBarLength = 84;
    @ConfigEntry.Gui.Tooltip
    private int sanityHudOffsetX = 0;
    @ConfigEntry.Gui.Tooltip
    private int sanityHudOffsetY = 0;
    @ConfigEntry.Gui.Tooltip
    private boolean sanityHudShowNumber = true;
    @ConfigEntry.Gui.Tooltip
    private String sanityHudNumberFormat = "value";
    @ConfigEntry.Gui.Tooltip
    private boolean sanityHudShowInCreative = true;
    @ConfigEntry.Gui.Tooltip
    private double sanityVisualIntensity = 0.6;

    private static double clampFinite(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) {
            value = fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 加载/保存配置时校正所有数值范围与相互依赖关系。
     */
    public void validate() {
        this.maxValue = clampFinite(this.maxValue, 10.0, 1000.0, 100.0);
        this.hysteresisMargin = clampFinite(this.hysteresisMargin, 0.0, Math.min(20.0, this.maxValue * 0.2), 3.0);
        this.breachThreshold = clampFinite(this.breachThreshold, 0.0, Math.min(50.0, this.maxValue - 1.0), 15.0);
        double minRestore = Math.min(this.maxValue, this.breachThreshold + 1.0);
        this.breachRestoreValue = clampFinite(this.breachRestoreValue, minRestore, this.maxValue, minRestore);
        this.breachLockSeconds = clampFinite(this.breachLockSeconds, 0.0, 120.0, 8.0);
        this.breachReentryGraceSeconds = clampFinite(this.breachReentryGraceSeconds, 0.0, 300.0, 10.0);
        this.lockedRegenMultiplier = clampFinite(this.lockedRegenMultiplier, 0.0, 2.0, 0.5);

        if (this.deathSanityMode == null || !DEATH_MODES.contains(this.deathSanityMode)) {
            this.deathSanityMode = "restore_fraction";
        }
        this.deathRestoreFraction = clampFinite(this.deathRestoreFraction, 0.1, 1.0, 0.75);

        this.overcastHealthToSanity = clampFinite(this.overcastHealthToSanity, 0.0, 20.0, 1.2);
        this.fracturedOvercastSanityMultiplier = clampFinite(this.fracturedOvercastSanityMultiplier, 1.0, 5.0, 1.15);

        this.mishapSanityCost = clampFinite(this.mishapSanityCost, 0.0, 50.0, 2.0);
        this.mishapMaxPerSecond = clampFinite(this.mishapMaxPerSecond, 0.0, 100.0, 4.0);
        this.mishapBurstCap = clampFinite(this.mishapBurstCap, 0.0, 200.0, 8.0);

        this.enemyDomainDrainPerSecond = clampFinite(this.enemyDomainDrainPerSecond, 0.0, 50.0, 0.8);
        this.domainExitGraceSeconds = clampFinite(this.domainExitGraceSeconds, 0.0, 120.0, 5.0);
        this.domainDispelledSanityCost = clampFinite(this.domainDispelledSanityCost, 0.0, 200.0, 12.0);
        this.domainDispelMaxPerSecond = clampFinite(this.domainDispelMaxPerSecond, 0.0, 500.0, 24.0);

        this.infiniteVoidHitSanity = clampFinite(this.infiniteVoidHitSanity, 0.0, 200.0, 30.0);
        this.infiniteVoidDrainPerSecond = clampFinite(this.infiniteVoidDrainPerSecond, 0.0, 50.0, 0.5);
        this.voidExtraLockThreshold = clampFinite(this.voidExtraLockThreshold, 0.0, this.maxValue, 40.0);
        this.voidMaxExtraLockSeconds = clampFinite(this.voidMaxExtraLockSeconds, 0.0, 120.0, 10.0);
        this.voidExtraLockPerMissingPoint = clampFinite(this.voidExtraLockPerMissingPoint, 0.0, 5.0, 0.4);

        this.idleTransfigurationSanityCost = clampFinite(this.idleTransfigurationSanityCost, 0.0, 100.0, 5.0);
        this.mindEnvScheduleSanityCost = clampFinite(this.mindEnvScheduleSanityCost, 0.0, 50.0, 1.0);

        this.naturalRegenPerSecond = clampFinite(this.naturalRegenPerSecond, 0.0, 20.0, 0.2);
        this.crystalAuraRadius = Math.floor(clampFinite(this.crystalAuraRadius, 0.0, 16.0, 4.0));
        this.crystalAuraRegenMultiplier = clampFinite(this.crystalAuraRegenMultiplier, 1.0, 10.0, 2.0);
        this.amethystDustRestore = clampFinite(this.amethystDustRestore, 0.0, 100.0, 6.0);
        this.amethystShardRestore = clampFinite(this.amethystShardRestore, 0.0, 200.0, 15.0);
        this.crystalCalmCooldownSeconds = clampFinite(this.crystalCalmCooldownSeconds, 0.0, 120.0, 6.0);
        this.sleepRestoreFraction = clampFinite(this.sleepRestoreFraction, 0.0, 1.0, 0.75);

        if (this.sanityHudAnchor == null || !HUD_ANCHORS.contains(this.sanityHudAnchor)) {
            this.sanityHudAnchor = "right_middle";
        }
        this.sanityHudBarWidth = Math.max(4, Math.min(32, this.sanityHudBarWidth));
        this.sanityHudBarLength = Math.max(24, Math.min(256, this.sanityHudBarLength));
        this.sanityHudOffsetX = Math.max(-200, Math.min(200, this.sanityHudOffsetX));
        this.sanityHudOffsetY = Math.max(-300, Math.min(300, this.sanityHudOffsetY));
        if (this.sanityHudNumberFormat == null || !HUD_NUMBER_FORMATS.contains(this.sanityHudNumberFormat)) {
            this.sanityHudNumberFormat = "value";
        }
        this.sanityVisualIntensity = clampFinite(this.sanityVisualIntensity, 0.0, 1.0, 0.6);

        this.fracturedMediaCostMultiplier = clampFinite(this.fracturedMediaCostMultiplier, 0.0, 1.0, 0.3);
        this.fracturedRegenMultiplier = clampFinite(this.fracturedRegenMultiplier, 0.0, 2.0, 0.5);

        this.nightmareTouchSanityCost = clampFinite(this.nightmareTouchSanityCost, 0.0, 50.0, 2.0);
        this.nightmareSpawnCooldownSeconds = clampFinite(this.nightmareSpawnCooldownSeconds, 10.0, 3600.0, 40.0);
        this.nightmareManifestThreshold = clampFinite(this.nightmareManifestThreshold, 1.0,
            Math.max(1.0, this.maxValue - 1.0), Math.min(25.0, this.maxValue * 0.25));
        this.manifestTouchSanityCost = clampFinite(this.manifestTouchSanityCost, 0.0, 50.0, 8.0);
        this.heartCalmSanityRestore = clampFinite(this.heartCalmSanityRestore, 0.0, 50.0, 6.0);
        this.breachNightmareSanityRestore = clampFinite(this.breachNightmareSanityRestore, 0.0, 50.0, 8.0);
        this.manifestKillSanityRestore = clampFinite(this.manifestKillSanityRestore, 0.0, 100.0, 12.0);
        this.nightmareRestoreCapPerMinute = clampFinite(this.nightmareRestoreCapPerMinute, 0.0, 500.0, 60.0);

        this.psychicShockSelfSanityCost = clampFinite(this.psychicShockSelfSanityCost, 0.0, 50.0, 3.0);
        this.psychicShockTargetSanityDamage = clampFinite(this.psychicShockTargetSanityDamage, 0.0, 100.0, 15.0);
        this.psychicShockResilienceSeconds = clampFinite(this.psychicShockResilienceSeconds, 0.0, 120.0, 10.0);
        this.psychicShockResilienceMultiplier = clampFinite(this.psychicShockResilienceMultiplier, 0.0, 1.0, 0.25);

        this.barrierShieldDurationSeconds = clampFinite(this.barrierShieldDurationSeconds, 1.0, 600.0, 30.0);
        this.barrierShieldDurability = clampFinite(this.barrierShieldDurability, 5.0, 500.0, 30.0);
        this.barrierShieldDomainDrainReduction = clampFinite(this.barrierShieldDomainDrainReduction, 0.0, 1.0, 0.75);
        this.barrierShieldVoidLockReduction = clampFinite(this.barrierShieldVoidLockReduction, 0.0, 1.0, 0.4);
        this.barrierShieldVoidHitShieldShare = clampFinite(this.barrierShieldVoidHitShieldShare, 0.0, 1.0, 0.5);

        this.burnDustPerSanity = clampFinite(this.burnDustPerSanity, 0.2, 20.0, 2.0);
        this.burnSanityFloor = clampFinite(this.burnSanityFloor, 0.0, 100.0, 16.0);
        this.reversalMaxConvert = clampFinite(this.reversalMaxConvert, 1.0, 200.0, 40.0);
        this.reversalSanityToHealth = clampFinite(this.reversalSanityToHealth, 0.05, 5.0, 0.35);
        this.reversalHealthPerSanity = clampFinite(this.reversalHealthPerSanity, 0.05, 5.0, 0.5);

        this.flowDurationSeconds = clampFinite(this.flowDurationSeconds, 2.0, 120.0, 20.0);
        this.flowWindowTicks = Math.max(1, Math.min(15, this.flowWindowTicks));
        this.flowMediaCostMultiplier = clampFinite(this.flowMediaCostMultiplier, 0.1, 1.0, 0.85);
        this.flowSanityRegenMultiplier = clampFinite(this.flowSanityRegenMultiplier, 0.0, 10.0, 1.5);

        this.truthSanityBonusPerPage = clampFinite(this.truthSanityBonusPerPage, 0.5, 20.0, 2.0);
        this.truthSanityBonusCap = clampFinite(this.truthSanityBonusCap, 0.0, 200.0, 30.0);

        this.soulElixirRestore = clampFinite(this.soulElixirRestore, 0.0, 200.0, 40.0);
        this.soulElixirVulnerabilitySeconds = clampFinite(this.soulElixirVulnerabilitySeconds, 0.0, 3600.0, 120.0);
        this.soulElixirVulnerabilityMultiplier = clampFinite(this.soulElixirVulnerabilityMultiplier, 1.0, 5.0, 1.5);
        this.calmingPotionDurationSeconds = clampFinite(this.calmingPotionDurationSeconds, 1.0, 600.0, 30.0);
        this.calmingPotionRegenMultiplier = clampFinite(this.calmingPotionRegenMultiplier, 1.0, 10.0, 2.0);

        this.dreamWhisperThreshold = clampFinite(this.dreamWhisperThreshold, 0.0, this.maxValue, 70.0);
        this.dreamWhisperChance = clampFinite(this.dreamWhisperChance, 0.0, 1.0, 0.25);
    }

    public boolean getEnabled() { return enabled; }
    public double getMaxValue() { return maxValue; }
    public double getHysteresisMargin() { return hysteresisMargin; }
    public double getBreachThreshold() { return breachThreshold; }
    public double getBreachRestoreValue() { return breachRestoreValue; }
    public double getBreachLockSeconds() { return breachLockSeconds; }
    public double getBreachReentryGraceSeconds() { return breachReentryGraceSeconds; }
    public double getLockedRegenMultiplier() { return lockedRegenMultiplier; }
    public String getDeathSanityMode() { return deathSanityMode; }
    public double getDeathRestoreFraction() { return deathRestoreFraction; }
    public double getOvercastHealthToSanity() { return overcastHealthToSanity; }
    public double getFracturedOvercastSanityMultiplier() { return fracturedOvercastSanityMultiplier; }
    public double getMishapSanityCost() { return mishapSanityCost; }
    public double getMishapMaxPerSecond() { return mishapMaxPerSecond; }
    public double getMishapBurstCap() { return mishapBurstCap; }
    public boolean getMishapIgnoreDisallowed() { return mishapIgnoreDisallowed; }
    public double getEnemyDomainDrainPerSecond() { return enemyDomainDrainPerSecond; }
    public double getDomainExitGraceSeconds() { return domainExitGraceSeconds; }
    public double getDomainDispelledSanityCost() { return domainDispelledSanityCost; }
    public double getDomainDispelMaxPerSecond() { return domainDispelMaxPerSecond; }
    public double getInfiniteVoidHitSanity() { return infiniteVoidHitSanity; }
    public double getInfiniteVoidDrainPerSecond() { return infiniteVoidDrainPerSecond; }
    public double getVoidExtraLockThreshold() { return voidExtraLockThreshold; }
    public double getVoidMaxExtraLockSeconds() { return voidMaxExtraLockSeconds; }
    public double getVoidExtraLockPerMissingPoint() { return voidExtraLockPerMissingPoint; }
    public double getIdleTransfigurationSanityCost() { return idleTransfigurationSanityCost; }
    public double getMindEnvScheduleSanityCost() { return mindEnvScheduleSanityCost; }
    public double getNaturalRegenPerSecond() { return naturalRegenPerSecond; }
    public double getCrystalAuraRadius() { return crystalAuraRadius; }
    public double getCrystalAuraRegenMultiplier() { return crystalAuraRegenMultiplier; }
    public double getAmethystDustRestore() { return amethystDustRestore; }
    public double getAmethystShardRestore() { return amethystShardRestore; }
    public double getCrystalCalmCooldownSeconds() { return crystalCalmCooldownSeconds; }
    public double getSleepRestoreFraction() { return sleepRestoreFraction; }
    public boolean getSanityAffectsCreative() { return sanityAffectsCreative; }
    public boolean getSanityHudEnabled() { return sanityHudEnabled; }
    public String getSanityHudAnchor() { return sanityHudAnchor; }
    public int getSanityHudBarWidth() { return sanityHudBarWidth; }
    public int getSanityHudBarLength() { return sanityHudBarLength; }
    public int getSanityHudOffsetX() { return sanityHudOffsetX; }
    public int getSanityHudOffsetY() { return sanityHudOffsetY; }
    public boolean getSanityHudShowNumber() { return sanityHudShowNumber; }
    public String getSanityHudNumberFormat() { return sanityHudNumberFormat; }
    public boolean getSanityHudShowInCreative() { return sanityHudShowInCreative; }
    public double getSanityVisualIntensity() { return sanityVisualIntensity; }
    public boolean getEnableFracturedDiscount() { return enableFracturedDiscount; }
    public double getFracturedMediaCostMultiplier() { return fracturedMediaCostMultiplier; }
    public double getFracturedRegenMultiplier() { return fracturedRegenMultiplier; }
    public boolean getEnableNightmares() { return enableNightmares; }
    public double getNightmareTouchSanityCost() { return nightmareTouchSanityCost; }
    public double getNightmareSpawnCooldownSeconds() { return nightmareSpawnCooldownSeconds; }
    public double getNightmareManifestThreshold() { return nightmareManifestThreshold; }
    public double getManifestTouchSanityCost() { return manifestTouchSanityCost; }
    public double getHeartCalmSanityRestore() { return heartCalmSanityRestore; }
    public double getBreachNightmareSanityRestore() { return breachNightmareSanityRestore; }
    public double getManifestKillSanityRestore() { return manifestKillSanityRestore; }
    public boolean getNightmareDropResidueEnabled() { return nightmareDropResidueEnabled; }
    public double getNightmareRestoreCapPerMinute() { return nightmareRestoreCapPerMinute; }
    public boolean getEnablePsychicShock() { return enablePsychicShock; }
    public double getPsychicShockSelfSanityCost() { return psychicShockSelfSanityCost; }
    public double getPsychicShockTargetSanityDamage() { return psychicShockTargetSanityDamage; }
    public double getPsychicShockResilienceSeconds() { return psychicShockResilienceSeconds; }
    public double getPsychicShockResilienceMultiplier() { return psychicShockResilienceMultiplier; }
    public boolean getEnableBarrierShield() { return enableBarrierShield; }
    public double getBarrierShieldDurationSeconds() { return barrierShieldDurationSeconds; }
    public double getBarrierShieldDurability() { return barrierShieldDurability; }
    public double getBarrierShieldDomainDrainReduction() { return barrierShieldDomainDrainReduction; }
    public double getBarrierShieldVoidLockReduction() { return barrierShieldVoidLockReduction; }
    public double getBarrierShieldVoidHitShieldShare() { return barrierShieldVoidHitShieldShare; }
    public boolean getEnableSanityBurn() { return enableSanityBurn; }
    public double getBurnDustPerSanity() { return burnDustPerSanity; }
    public double getBurnSanityFloor() { return burnSanityFloor; }
    public double getReversalMaxConvert() { return reversalMaxConvert; }
    public double getReversalSanityToHealth() { return reversalSanityToHealth; }
    public double getReversalHealthPerSanity() { return reversalHealthPerSanity; }
    public boolean getEnableCurseFlow() { return enableCurseFlow; }
    public double getFlowDurationSeconds() { return flowDurationSeconds; }
    public int getFlowWindowTicks() { return flowWindowTicks; }
    public double getFlowMediaCostMultiplier() { return flowMediaCostMultiplier; }
    public double getFlowSanityRegenMultiplier() { return flowSanityRegenMultiplier; }
    public boolean getEnableTruthVerses() { return enableTruthVerses; }
    public double getTruthSanityBonusPerPage() { return truthSanityBonusPerPage; }
    public double getTruthSanityBonusCap() { return truthSanityBonusCap; }
    public boolean getEnableSoulElixir() { return enableSoulElixir; }
    public double getSoulElixirRestore() { return soulElixirRestore; }
    public double getSoulElixirVulnerabilitySeconds() { return soulElixirVulnerabilitySeconds; }
    public double getSoulElixirVulnerabilityMultiplier() { return soulElixirVulnerabilityMultiplier; }
    public boolean getEnableCalmingPotion() { return enableCalmingPotion; }
    public double getCalmingPotionDurationSeconds() { return calmingPotionDurationSeconds; }
    public double getCalmingPotionRegenMultiplier() { return calmingPotionRegenMultiplier; }
    public boolean getEnableDreamWhisper() { return enableDreamWhisper; }
    public double getDreamWhisperThreshold() { return dreamWhisperThreshold; }
    public double getDreamWhisperChance() { return dreamWhisperChance; }
}
