package dev.hexspoon.client;

import dev.hexspoon.network.MsgSanitySyncS2C;

/**
 * 客户端侧理智值缓存（只读服务端同步下来的快照，不读取本地 server.json）。
 */
public final class SanityClientState {
    private SanityClientState() {}

    private static boolean connected = false;
    private static double displayedSanity = 100.0;

    private static long lockUntilMs = 0L;
    private static long calmCooldownUntilMs = 0L;
    private static long shieldUntilMs = 0L;
    private static long burnUntilMs = 0L;
    private static long flowUntilMs = 0L;
    private static float shieldDurabilityFraction = 0f;

    private static boolean enabled = true;
    private static boolean hudEnabled = true;
    private static boolean hudShowNumber = true;
    private static boolean hudShowInCreative = false;
    private static boolean vulnerable = false;
    private static int numberFormatOrdinal = 0;
    private static int anchorOrdinal = 0;
    private static int hudBarWidth = 8;
    private static int hudBarLength = 84;
    private static int hudOffsetX = 0;
    private static int hudOffsetY = 0;
    private static float visualIntensity = 0.6f;

    private static int activeBannerKind = 0;
    private static long bannerShowUntilMs = 0L;
    private static int activeBannerPriority = 0;

    public static void applySync(MsgSanitySyncS2C msg) {
        long now = System.currentTimeMillis();
        connected = true;

        lockUntilMs = msg.lockRemainingSeconds() > 0f ? now + (long) (msg.lockRemainingSeconds() * 1000f) : 0L;
        calmCooldownUntilMs = msg.calmCooldownRemainingSeconds() > 0f
            ? now + (long) (msg.calmCooldownRemainingSeconds() * 1000f) : 0L;
        shieldUntilMs = msg.shieldRemainingSeconds() > 0f
            ? now + (long) (msg.shieldRemainingSeconds() * 1000f) : 0L;
        burnUntilMs = msg.burnRemainingSeconds() > 0f
            ? now + (long) (msg.burnRemainingSeconds() * 1000f) : 0L;
        flowUntilMs = msg.flowRemainingSeconds() > 0f
            ? now + (long) (msg.flowRemainingSeconds() * 1000f) : 0L;
        shieldDurabilityFraction = Math.max(0f, Math.min(1f, msg.shieldDurabilityFraction()));

        byte flags = msg.clientFlags();
        enabled = (flags & MsgSanitySyncS2C.FLAG_ENABLED) != 0;
        hudEnabled = (flags & MsgSanitySyncS2C.FLAG_HUD_ENABLED) != 0;
        hudShowNumber = (flags & MsgSanitySyncS2C.FLAG_HUD_SHOW_NUMBER) != 0;
        hudShowInCreative = (flags & MsgSanitySyncS2C.FLAG_HUD_SHOW_IN_CREATIVE) != 0;
        vulnerable = (flags & MsgSanitySyncS2C.FLAG_VULNERABLE) != 0;
        numberFormatOrdinal = msg.numberFormatOrdinal() == 1 ? 1 : 0;
        anchorOrdinal = msg.anchorOrdinal() >= 0 && msg.anchorOrdinal() <= 2 ? msg.anchorOrdinal() : 0;
        hudBarWidth = msg.hudBarWidth();
        hudBarLength = msg.hudBarLength();
        hudOffsetX = msg.hudOffsetX();
        hudOffsetY = msg.hudOffsetY();
        visualIntensity = msg.visualIntensity();

        int kind = msg.bannerKind();
        if (kind != MsgSanitySyncS2C.BANNER_NONE) {
            int priority = bannerPriority(kind);
            boolean stillShowing = now < bannerShowUntilMs;
            if (priority > 0 && (!stillShowing || priority >= activeBannerPriority)) {
                activeBannerKind = kind;
                activeBannerPriority = priority;
                bannerShowUntilMs = now + bannerDurationMs(kind);
            }
        }
    }

    private static int bannerPriority(int kind) {
        return switch (kind) {
            case MsgSanitySyncS2C.BANNER_BREACH -> 3;
            case MsgSanitySyncS2C.BANNER_FRACTURE -> 2;
            case MsgSanitySyncS2C.BANNER_COLOUR -> 1;
            case MsgSanitySyncS2C.BANNER_DREAM_1, MsgSanitySyncS2C.BANNER_DREAM_2,
                MsgSanitySyncS2C.BANNER_DREAM_3 -> 1;
            default -> 0;
        };
    }

    private static long bannerDurationMs(int kind) {
        return switch (kind) {
            case MsgSanitySyncS2C.BANNER_BREACH -> 5000L;
            case MsgSanitySyncS2C.BANNER_FRACTURE -> 5000L;
            case MsgSanitySyncS2C.BANNER_COLOUR -> 6000L;
            case MsgSanitySyncS2C.BANNER_DREAM_1, MsgSanitySyncS2C.BANNER_DREAM_2,
                MsgSanitySyncS2C.BANNER_DREAM_3 -> 6000L;
            default -> 0L;
        };
    }

    public static void reset() {
        connected = false;
        displayedSanity = 100.0;
        lockUntilMs = 0L;
        calmCooldownUntilMs = 0L;
        shieldUntilMs = 0L;
        burnUntilMs = 0L;
        flowUntilMs = 0L;
        shieldDurabilityFraction = 0f;
        enabled = true;
        hudEnabled = true;
        hudShowNumber = true;
        hudShowInCreative = false;
        vulnerable = false;
        numberFormatOrdinal = 0;
        anchorOrdinal = 0;
        hudBarWidth = 8;
        hudBarLength = 84;
        hudOffsetX = 0;
        hudOffsetY = 0;
        visualIntensity = 0.6f;
        activeBannerKind = 0;
        activeBannerPriority = 0;
        bannerShowUntilMs = 0L;
    }

    public static boolean isConnected() { return connected; }
    public static boolean isEnabled() { return enabled; }
    public static boolean isHudEnabled() { return hudEnabled; }
    public static boolean isHudShowNumber() { return hudShowNumber; }
    public static boolean isHudShowInCreative() { return hudShowInCreative; }
    public static boolean isVulnerable() { return vulnerable; }
    public static int getNumberFormatOrdinal() { return numberFormatOrdinal; }
    public static int getAnchorOrdinal() { return anchorOrdinal; }
    public static int getHudBarWidth() { return hudBarWidth; }
    public static int getHudBarLength() { return hudBarLength; }
    public static int getHudOffsetX() { return hudOffsetX; }
    public static int getHudOffsetY() { return hudOffsetY; }
    public static float getVisualIntensity() { return visualIntensity; }

    public static long getLockRemainingMs() {
        long rem = lockUntilMs - System.currentTimeMillis();
        return Math.max(0L, rem);
    }

    public static long getCalmCooldownRemainingMs() {
        long rem = calmCooldownUntilMs - System.currentTimeMillis();
        return Math.max(0L, rem);
    }

    public static long getShieldRemainingMs() {
        long rem = shieldUntilMs - System.currentTimeMillis();
        return Math.max(0L, rem);
    }

    public static long getBurnRemainingMs() {
        return Math.max(0L, burnUntilMs - System.currentTimeMillis());
    }

    public static long getFlowRemainingMs() {
        return Math.max(0L, flowUntilMs - System.currentTimeMillis());
    }

    public static float getShieldDurabilityFraction() {
        return shieldDurabilityFraction;
    }

    public static int getActiveBannerKind() {
        if (System.currentTimeMillis() >= bannerShowUntilMs) {
            return 0;
        }
        return activeBannerKind;
    }

    public static long getBannerShowUntilMs() {
        return bannerShowUntilMs;
    }

    public static double getDisplayedSanity() {
        return displayedSanity;
    }

    public static void setDisplayedSanity(double value) {
        displayedSanity = value;
    }
}
