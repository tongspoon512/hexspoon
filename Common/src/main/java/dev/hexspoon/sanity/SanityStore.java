package dev.hexspoon.sanity;

import net.minecraft.server.level.ServerPlayer;

/**
 * 理智值玩家数据的平台存储抽象。
 * <p>
 * Fabric 端由 CCA 组件 {@code hexspoon:sanity} 实现，NeoForge 端由同名玩家 Data Attachment 实现，
 * 两端字段一致（sanity / initialized / lockEndGameTime），随玩家存档独立保存，类似个人媒质条。
 */
public final class SanityStore {
    private SanityStore() {}

    public interface Platform {
        double getSanity(ServerPlayer player);
        void setSanity(ServerPlayer player, double sanity);

        boolean isInitialized(ServerPlayer player);
        void setInitialized(ServerPlayer player, boolean initialized);

        boolean isMigrated(ServerPlayer player);
        void setMigrated(ServerPlayer player, boolean migrated);

        long getLockEnd(ServerPlayer player);
        void setLockEnd(ServerPlayer player, long lockEndGameTime);
    }

    private static volatile Platform platform;

    public static void setPlatform(Platform p) {
        platform = p;
    }

    public static double getSanity(ServerPlayer player) {
        Platform p = platform;
        return p != null ? p.getSanity(player) : 100.0;
    }

    public static void setSanity(ServerPlayer player, double sanity) {
        Platform p = platform;
        if (p != null) {
            p.setSanity(player, sanity);
        }
    }

    public static boolean isInitialized(ServerPlayer player) {
        Platform p = platform;
        return p != null && p.isInitialized(player);
    }

    public static void setInitialized(ServerPlayer player, boolean initialized) {
        Platform p = platform;
        if (p != null) {
            p.setInitialized(player, initialized);
        }
    }

    public static boolean isMigrated(ServerPlayer player) {
        Platform p = platform;
        return p != null && p.isMigrated(player);
    }

    public static void setMigrated(ServerPlayer player, boolean migrated) {
        Platform p = platform;
        if (p != null) {
            p.setMigrated(player, migrated);
        }
    }

    public static long getLockEnd(ServerPlayer player) {
        Platform p = platform;
        return p != null ? p.getLockEnd(player) : 0L;
    }

    public static void setLockEnd(ServerPlayer player, long lockEndGameTime) {
        Platform p = platform;
        if (p != null) {
            p.setLockEnd(player, lockEndGameTime);
        }
    }
}
