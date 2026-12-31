package dev.hexspoon.logistics;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/**
 * 平台无关的物流网络操作入口。平台实现只在 Create 已加载时注册，内部直接调用 Create 的
 * 静态网络级 API（LogisticsManager.getSummaryOfNetwork / broadcastPackageRequest）。
 */
public final class LogisticsBridge {
    public interface Platform {
        /** 打开发报机界面：读取绑定网络库存并向玩家发送打开包。 */
        void open(ServerPlayer player, UUID networkId);

        /** 刷新库存快照。 */
        void refresh(ServerPlayer player, UUID networkId);

        /** 校验并广播发报单。 */
        void order(ServerPlayer player, UUID networkId, List<OrderLine> lines, String address);
    }

    public record OrderLine(int index, int count) {
    }

    private static volatile Platform platform;

    private LogisticsBridge() {
    }

    public static void setPlatform(Platform impl) {
        platform = impl;
    }

    public static boolean isAvailable() {
        return platform != null;
    }

    public static void open(ServerPlayer player, UUID networkId) {
        Platform impl = platform;
        if (impl != null) {
            impl.open(player, networkId);
        }
    }

    public static void refresh(ServerPlayer player, UUID networkId) {
        Platform impl = platform;
        if (impl != null) {
            impl.refresh(player, networkId);
        }
    }

    public static void order(ServerPlayer player, UUID networkId, List<OrderLine> lines, String address) {
        Platform impl = platform;
        if (impl != null) {
            impl.order(player, networkId, lines, address);
        }
    }
}
