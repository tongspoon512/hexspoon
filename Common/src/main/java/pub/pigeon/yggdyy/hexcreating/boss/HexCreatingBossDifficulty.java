package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.world.Difficulty;

/**
 * Boss 难度倍率表：血量固定 1200，其余参数按难度缩放。
 */
public final class HexCreatingBossDifficulty {
    public static final int PHASE2_ROUND_TICKS = 30 * 20;
    public static final int OVERLOAD_TICKS = 6 * 20;
    public static final int COOLDOWN_TICKS = 10 * 20;

    private HexCreatingBossDifficulty() {
    }

    /** 龙息地池的触发间隔（tick）。 */
    public static int breathPoolInterval(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 200 : difficulty == Difficulty.HARD ? 120 : 160;
    }

    /** 撞地尖牙阵的冷却（tick）。 */
    public static int slamCooldown(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 300 : difficulty == Difficulty.HARD ? 200 : 240;
    }

    /** 正弦波粒子射线的冷却（tick）。 */
    public static int rayCooldown(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 220 : difficulty == Difficulty.HARD ? 140 : 180;
    }

    /** 正弦波粒子射线的速度倍率（基础 0.25 格/tick）。 */
    public static double raySpeedMultiplier(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 0.7 : difficulty == Difficulty.HARD ? 1.3 : 1.0;
    }

    /** 触手包抄的冷却（tick）。 */
    public static int grabCooldown(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 360 : difficulty == Difficulty.HARD ? 240 : 300;
    }

    /** 触手包抄期间每秒流失的理智。 */
    public static double grabSanityPerSecond(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 8.0 : difficulty == Difficulty.HARD ? 18.0 : 12.0;
    }

    public static double attackMultiplier(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 0.6 : difficulty == Difficulty.HARD ? 1.4 : 1.0;
    }

    public static double boltSpeedMultiplier(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 0.7 : difficulty == Difficulty.HARD ? 1.3 : 1.0;
    }

    public static int phase1BoltCount(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 1 : 2;
    }

    public static int phase3BoltCount(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 1 : difficulty == Difficulty.HARD ? 5 : 3;
    }

    public static int domainRadius(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 28 : difficulty == Difficulty.HARD ? 36 : 32;
    }

    public static double domainDrainMultiplier(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 0.5 : difficulty == Difficulty.HARD ? 1.5 : 1.0;
    }

    public static int windupTicks(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 100 : difficulty == Difficulty.HARD ? 60 : 80;
    }

    /** 魔弹命中玩家时附带的理智震伤。 */
    public static double boltSanityDamage(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 1.0 : difficulty == Difficulty.HARD ? 3.0 : 2.0;
    }

    public static int voidLockSeconds(Difficulty difficulty) {
        return difficulty == Difficulty.EASY ? 8 : difficulty == Difficulty.HARD ? 14 : 10;
    }
}
