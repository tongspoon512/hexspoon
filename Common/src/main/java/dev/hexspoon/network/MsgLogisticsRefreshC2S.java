package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.logistics.LogisticsBridge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

import static dev.hexspoon.HexSpoon.id;

/**
 * 客户端请求刷新发报机库存快照。
 */
public record MsgLogisticsRefreshC2S(UUID networkId) implements IMessage {
    public static final Identifier ID = id("logistics/refresh");

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeUUID(networkId);
    }

    public static MsgLogisticsRefreshC2S deserialize(ByteBuf buffer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(buffer);
        return new MsgLogisticsRefreshC2S(buf.readUUID());
    }

    public static void handle(ServerPlayer sender, MsgLogisticsRefreshC2S msg) {
        LogisticsBridge.refresh(sender, msg.networkId());
    }
}
