package dev.hexspoon.fabric.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.network.MsgGridSpacingUpdateC2S;
import dev.hexspoon.network.MsgLogisticsOpenS2C;
import dev.hexspoon.network.MsgLogisticsOrderC2S;
import dev.hexspoon.network.MsgLogisticsRefreshC2S;
import dev.hexspoon.network.MsgLogisticsStockS2C;
import dev.hexspoon.network.MsgPullClipboardS2C;
import dev.hexspoon.network.MsgPushClipboardC2S;
import gay.object.hexdebug.networking.MsgSplicingTableActionC2S;
import gay.object.hexdebug.networking.MsgSplicingTableDrawPatternC2S;
import gay.object.hexdebug.networking.MsgSplicingTableGetDataC2S;
import gay.object.hexdebug.networking.MsgSplicingTableNewDataS2C;
import gay.object.hexdebug.networking.MsgSplicingTableSelectC2S;
import gay.object.hexdebug.networking.MsgSplicingTableViewC2S;
import miyucomics.hexcassettes.network.MsgCassetteRemoveC2S;
import miyucomics.hexcassettes.network.MsgCassetteSyncRequestC2S;
import miyucomics.hexcassettes.network.MsgCassetteSyncS2C;
import miyucomics.hexcassettes.client.CassetteClientStorage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * HexSpoon 附属内容（剪接台、磁带）的 Fabric 网络包注册与发送。
 */
public class HexSpoonPacketHandler {
    private static final Map<Identifier, CustomPacketPayload.Type<HexPayload<?>>> TYPES = new HashMap<>();

    public record HexPayload<T extends IMessage>(CustomPacketPayload.Type<HexPayload<T>> type, T msg)
        implements CustomPacketPayload {
    }

    public static void init() {
        // C2S 与 S2C 分开注册，避免把下行包类型暴露给服务端接收器
        var splicingGetData = registerC2SType(MsgSplicingTableGetDataC2S.ID, MsgSplicingTableGetDataC2S::deserialize);
        var splicingSelect = registerC2SType(MsgSplicingTableSelectC2S.ID, MsgSplicingTableSelectC2S::deserialize);
        var splicingView = registerC2SType(MsgSplicingTableViewC2S.ID, MsgSplicingTableViewC2S::deserialize);
        var splicingAction = registerC2SType(MsgSplicingTableActionC2S.ID, MsgSplicingTableActionC2S::deserialize);
        var splicingDrawPattern = registerC2SType(MsgSplicingTableDrawPatternC2S.ID,
            MsgSplicingTableDrawPatternC2S::deserialize);
        var splicingNewData = registerS2CType(MsgSplicingTableNewDataS2C.ID, MsgSplicingTableNewDataS2C::deserialize);

        var clipboardPull = registerS2CType(MsgPullClipboardS2C.ID, MsgPullClipboardS2C::deserialize);
        registerC2SType(MsgPushClipboardC2S.ID, MsgPushClipboardC2S::deserialize);

        registerC2SType(MsgGridSpacingUpdateC2S.ID, MsgGridSpacingUpdateC2S::deserialize);
        var sanitySync = registerS2CType(dev.hexspoon.network.MsgSanitySyncS2C.ID,
            dev.hexspoon.network.MsgSanitySyncS2C::deserialize);
        var clairvoyance = registerS2CType(dev.hexspoon.network.MsgClairvoyanceS2C.ID,
            dev.hexspoon.network.MsgClairvoyanceS2C::deserialize);
        registerC2SType(MsgLogisticsRefreshC2S.ID, MsgLogisticsRefreshC2S::deserialize);
        registerC2SType(MsgLogisticsOrderC2S.ID, MsgLogisticsOrderC2S::deserialize);
        var logisticsOpen = registerS2CType(MsgLogisticsOpenS2C.ID, MsgLogisticsOpenS2C::deserialize);
        var logisticsStock = registerS2CType(MsgLogisticsStockS2C.ID, MsgLogisticsStockS2C::deserialize);
        var cassetteSync = registerS2CType(MsgCassetteSyncS2C.ID, MsgCassetteSyncS2C::deserialize);
        registerC2SType(MsgCassetteRemoveC2S.ID, MsgCassetteRemoveC2S::deserialize);
        registerC2SType(MsgCassetteSyncRequestC2S.ID, MsgCassetteSyncRequestC2S::deserialize);
        registerC2SType(pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S.ID,
            pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S::deserialize);

        registerServerReceiver(MsgSplicingTableGetDataC2S.ID,
            (msg, server, player) -> MsgSplicingTableGetDataC2S.handle(player));
        registerServerReceiver(MsgSplicingTableSelectC2S.ID,
            (msg, server, player) -> MsgSplicingTableSelectC2S.handle(player, (MsgSplicingTableSelectC2S) msg));
        registerServerReceiver(MsgSplicingTableViewC2S.ID,
            (msg, server, player) -> MsgSplicingTableViewC2S.handle(player, (MsgSplicingTableViewC2S) msg));
        registerServerReceiver(MsgSplicingTableActionC2S.ID,
            (msg, server, player) -> MsgSplicingTableActionC2S.handle(player, (MsgSplicingTableActionC2S) msg));
        registerServerReceiver(MsgSplicingTableDrawPatternC2S.ID,
            (msg, server, player) -> MsgSplicingTableDrawPatternC2S.handle(player, (MsgSplicingTableDrawPatternC2S) msg));
        registerServerReceiver(MsgPushClipboardC2S.ID, (msg, server, player) -> {
            var push = (MsgPushClipboardC2S) msg;
            if (allowClipboardPush(player, push)) {
                MsgPushClipboardC2S.handle(player, push);
            }
        });
        registerServerReceiver(MsgCassetteRemoveC2S.ID,
            (msg, server, player) -> MsgCassetteRemoveC2S.handle(player, (MsgCassetteRemoveC2S) msg));
        registerServerReceiver(MsgCassetteSyncRequestC2S.ID,
            (msg, server, player) -> MsgCassetteSyncRequestC2S.handle(player));
        registerServerReceiver(MsgGridSpacingUpdateC2S.ID,
            (msg, server, player) -> MsgGridSpacingUpdateC2S.handle(player, (MsgGridSpacingUpdateC2S) msg));
        registerServerReceiver(MsgLogisticsRefreshC2S.ID,
            (msg, server, player) -> MsgLogisticsRefreshC2S.handle(player, (MsgLogisticsRefreshC2S) msg));
        registerServerReceiver(MsgLogisticsOrderC2S.ID,
            (msg, server, player) -> MsgLogisticsOrderC2S.handle(player, (MsgLogisticsOrderC2S) msg));
        registerServerReceiver(pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S.ID,
            (msg, server, player) -> pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossSummon
                .handlePonderFinale(player));

        RECEIVERS.put(clipboardPull.id(),
            (msg, ctx) -> MsgPullClipboardS2C.handle((MsgPullClipboardS2C) msg));
        RECEIVERS.put(splicingNewData.id(),
            (msg, ctx) -> MsgSplicingTableNewDataS2C.handle((MsgSplicingTableNewDataS2C) msg));
        RECEIVERS.put(cassetteSync.id(),
            (msg, ctx) -> MsgCassetteSyncS2C.handle((MsgCassetteSyncS2C) msg));
        RECEIVERS.put(sanitySync.id(),
            (msg, ctx) -> dev.hexspoon.network.MsgSanitySyncS2C.handle((dev.hexspoon.network.MsgSanitySyncS2C) msg));
        RECEIVERS.put(clairvoyance.id(),
            (msg, ctx) -> dev.hexspoon.network.MsgClairvoyanceS2C.handle((dev.hexspoon.network.MsgClairvoyanceS2C) msg));
        RECEIVERS.put(logisticsOpen.id(),
            (msg, ctx) -> MsgLogisticsOpenS2C.handle((MsgLogisticsOpenS2C) msg));
        RECEIVERS.put(logisticsStock.id(),
            (msg, ctx) -> MsgLogisticsStockS2C.handle((MsgLogisticsStockS2C) msg));
    }

    // 剪贴板回传的保守限频与长度限制（隐私/防滥用加固）
    private static final long CLIPBOARD_PUSH_COOLDOWN_MS = 250L;
    private static final Map<ServerPlayer, Long> CLIPBOARD_PUSH_TIMES =
        Collections.synchronizedMap(new WeakHashMap<>());

    private static boolean allowClipboardPush(ServerPlayer player, MsgPushClipboardC2S msg) {
        int bytes = msg.code().getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MsgPullClipboardS2C.MAX_CODE_LENGTH) {
            return false;
        }
        long now = System.currentTimeMillis();
        synchronized (CLIPBOARD_PUSH_TIMES) {
            Long last = CLIPBOARD_PUSH_TIMES.get(player);
            if (last != null && now - last < CLIPBOARD_PUSH_COOLDOWN_MS) {
                return false;
            }
            CLIPBOARD_PUSH_TIMES.put(player, now);
        }
        return true;
    }

    private static final Map<Identifier, ClientReceiver> RECEIVERS = new HashMap<>();

    private interface ClientReceiver {
        void receive(IMessage msg, ClientPlayNetworking.Context ctx);
    }

    public static void initClient() {
        for (var entry : RECEIVERS.entrySet()) {
            var type = TYPES.get(entry.getKey());
            if (type == null) {
                continue;
            }
            registerClientReceiver(type, entry.getValue());
        }
        // 切换服务器/断开连接时清理客户端卡带缓存与理智 HUD 状态
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CassetteClientStorage.INSTANCE.clear();
            dev.hexspoon.client.SanityClientState.reset();
            dev.hexspoon.client.ClairvoyanceClientState.reset();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerClientReceiver(CustomPacketPayload.Type<HexPayload<?>> type,
        ClientReceiver receiver) {
        ClientPlayNetworking.registerGlobalReceiver((CustomPacketPayload.Type) type,
            (payload, ctx) -> receiver.receive(((HexPayload<?>) payload).msg(), ctx));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerServerReceiver(Identifier id, ServerReceiver receiver) {
        var type = TYPES.get(id);
        if (type == null) {
            return;
        }
        ServerPlayNetworking.registerGlobalReceiver((CustomPacketPayload.Type) type,
            (payload, ctx) -> receiver.receive(((HexPayload<?>) payload).msg(), ctx.server(), ctx.player()));
    }

    private interface ServerReceiver {
        void receive(IMessage msg, MinecraftServer server, ServerPlayer player);
    }

    private static <T extends IMessage> CustomPacketPayload.Type<HexPayload<T>> registerC2SType(Identifier id,
        Function<FriendlyByteBuf, T> decoder) {
        var type = new CustomPacketPayload.Type<HexPayload<T>>(id);
        PayloadTypeRegistry.serverboundPlay().register(type, codec(type, decoder));
        TYPES.put(id, (CustomPacketPayload.Type) type);
        return type;
    }

    private static <T extends IMessage> CustomPacketPayload.Type<HexPayload<T>> registerS2CType(Identifier id,
        Function<FriendlyByteBuf, T> decoder) {
        var type = new CustomPacketPayload.Type<HexPayload<T>>(id);
        PayloadTypeRegistry.clientboundPlay().register(type, codec(type, decoder));
        TYPES.put(id, (CustomPacketPayload.Type) type);
        return type;
    }

    private static <T extends IMessage> StreamCodec<FriendlyByteBuf, HexPayload<T>> codec(
        CustomPacketPayload.Type<HexPayload<T>> type, Function<FriendlyByteBuf, T> decoder) {
        return new StreamCodec<>() {
            @Override
            public HexPayload<T> decode(FriendlyByteBuf buf) {
                return new HexPayload<>(type, decoder.apply(buf));
            }

            @Override
            public void encode(FriendlyByteBuf buf, HexPayload<T> value) {
                value.msg().serialize(buf);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static HexPayload<?> wrap(IMessage message) {
        var type = TYPES.get(message.getFabricId());
        if (type == null) {
            throw new IllegalArgumentException("Unregistered message id " + message.getFabricId());
        }
        return new HexPayload(type, message);
    }

    public static void sendToServer(IMessage message) {
        ClientPlayNetworking.send(wrap(message));
    }

    public static void sendToPlayer(ServerPlayer player, IMessage message) {
        ServerPlayNetworking.send(player, wrap(message));
    }

    public static void sendToPlayers(Collection<ServerPlayer> players, IMessage message) {
        var packet = toClientboundPacket(message);
        for (var player : players) {
            player.connection.send(packet);
        }
    }

    @SuppressWarnings("unchecked")
    public static Packet<ClientGamePacketListener> toClientboundPacket(IMessage message) {
        return (Packet<ClientGamePacketListener>) (Packet<?>) new ClientboundCustomPayloadPacket(wrap(message));
    }
}
