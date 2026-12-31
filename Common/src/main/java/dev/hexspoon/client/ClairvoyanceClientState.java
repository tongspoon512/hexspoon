package dev.hexspoon.client;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * 客户端灵视缓存：由服务端 {@code MsgClairvoyanceS2C} 下发的紫水晶母岩坐标列表与激活状态。
 */
public final class ClairvoyanceClientState {
    private ClairvoyanceClientState() {}

    private static volatile List<BlockPos> positions = List.of();
    private static volatile boolean active = false;

    public static void setPositions(List<BlockPos> list) {
        positions = list == null ? List.of() : List.copyOf(list);
    }

    public static List<BlockPos> getPositions() {
        return positions;
    }

    public static void setActive(boolean value) {
        active = value;
    }

    public static boolean isActive() {
        return active;
    }

    public static void reset() {
        positions = List.of();
        active = false;
    }
}
