package dev.hexspoon.logistics;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * 玩家物流网络绑定数据的访问入口，由各加载器注入实现（Fabric 用 CCA 组件，NeoForge 用 data attachment）。
 * 保存绑定的物流网络 UUID 与上次使用的收件地址（蛙港地址）。
 */
public final class LogisticsBindingStore {
    public record Binding(UUID networkId, String lastAddress) {
        public Binding {
            lastAddress = lastAddress == null ? "" : lastAddress;
        }

        public static final Binding EMPTY = new Binding(null, "");
    }

    public interface Platform {
        Binding get(ServerPlayer player);

        void set(ServerPlayer player, Binding binding);
    }

    private static volatile Platform platform;

    private LogisticsBindingStore() {
    }

    public static void setPlatform(Platform impl) {
        platform = impl;
    }

    public static Binding get(ServerPlayer player) {
        Platform impl = platform;
        if (impl == null) {
            return Binding.EMPTY;
        }
        Binding binding = impl.get(player);
        return binding == null ? Binding.EMPTY : binding;
    }

    public static void set(ServerPlayer player, Binding binding) {
        Platform impl = platform;
        if (impl != null) {
            impl.set(player, binding == null ? Binding.EMPTY : binding);
        }
    }

    public static void setNetworkId(ServerPlayer player, UUID networkId) {
        Binding old = get(player);
        set(player, new Binding(networkId, old.lastAddress()));
    }

    public static void setLastAddress(ServerPlayer player, String address) {
        Binding old = get(player);
        set(player, new Binding(old.networkId(), address));
    }
}
