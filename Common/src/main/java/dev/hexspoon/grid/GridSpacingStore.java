package dev.hexspoon.grid;

import dev.hexspoon.attributes.HexSpoonAttributes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/**
 * 旧版咒术网格间距存储入口（Fabric 用 CCA 组件，NeoForge 用 data attachment），
 * 现仅用于登录时把旧存档数值一次性迁移到原版属性 {@code hexspoon:grid_spacing}。
 */
public final class GridSpacingStore {
    public interface Platform {
        double getSpacing(ServerPlayer player);

        void setSpacing(ServerPlayer player, double spacing);
    }

    private static volatile Platform platform;

    private GridSpacingStore() {
    }

    public static void setPlatform(Platform impl) {
        platform = impl;
    }

    public static double getSpacing(ServerPlayer player) {
        var impl = platform;
        return impl != null ? sanitize(impl.getSpacing(player)) : GridSpacingState.DEFAULT;
    }

    public static void setSpacing(ServerPlayer player, double spacing) {
        var impl = platform;
        if (impl != null) {
            impl.setSpacing(player, sanitize(spacing));
        }
    }

    /** 把旧版玩家数据中的网格间距一次性搬到属性，并把旧值清回默认，避免重复覆盖。 */
    public static void migrateLegacy(ServerPlayer player) {
        var inst = player.getAttribute(HexSpoonAttributes.holder(HexSpoonAttributes.GRID_SPACING));
        if (inst == null) {
            return;
        }
        double legacy = getSpacing(player);
        if (Math.abs(legacy - GridSpacingState.DEFAULT) > 1e-6) {
            inst.setBaseValue(legacy);
            setSpacing(player, GridSpacingState.DEFAULT);
        }
    }

    private static double sanitize(double value) {
        return Double.isFinite(value) ? Mth.clamp(value, GridSpacingState.MIN, GridSpacingState.MAX)
            : GridSpacingState.DEFAULT;
    }
}
