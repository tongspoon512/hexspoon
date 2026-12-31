package dev.hexspoon.logistics;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端保存每位玩家最近一次打开/刷新的库存快照，供下单时按索引解析物品并做校验。
 */
public final class LogisticsSessions {
    public record Session(UUID networkId, List<StockEntry> entries, int contributingLinks) {
    }

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private LogisticsSessions() {
    }

    public static void put(ServerPlayer player, Session session) {
        SESSIONS.put(player.getUUID(), session);
    }

    public static Session get(ServerPlayer player) {
        return SESSIONS.get(player.getUUID());
    }

    public static void remove(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
    }

    public static void clearAll() {
        SESSIONS.clear();
    }
}
