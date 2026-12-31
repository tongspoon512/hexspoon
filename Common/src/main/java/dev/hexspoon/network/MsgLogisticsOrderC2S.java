package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.logistics.LogisticsBridge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.hexspoon.HexSpoon.id;

/**
 * 客户端提交发报单：物品以当前库存快照的下标表示，服务端会按快照与实时库存重新校验。
 */
public record MsgLogisticsOrderC2S(UUID networkId, String address,
                                   List<LogisticsBridge.OrderLine> lines) implements IMessage {
    public static final Identifier ID = id("logistics/order");
    private static final int MAX_LINES = 64;
    private static final int MAX_ADDRESS = 64;

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeUUID(networkId);
        buf.writeUtf(address == null ? "" : address, MAX_ADDRESS);
        int count = Math.min(lines.size(), MAX_LINES);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            LogisticsBridge.OrderLine line = lines.get(i);
            buf.writeVarInt(line.index());
            buf.writeVarInt(line.count());
        }
    }

    public static MsgLogisticsOrderC2S deserialize(ByteBuf buffer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(buffer);
        UUID networkId = buf.readUUID();
        String address = buf.readUtf(MAX_ADDRESS);
        int count = Math.max(0, Math.min(buf.readVarInt(), MAX_LINES));
        List<LogisticsBridge.OrderLine> lines = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            lines.add(new LogisticsBridge.OrderLine(buf.readVarInt(), buf.readVarInt()));
        }
        return new MsgLogisticsOrderC2S(networkId, address, lines);
    }

    public static void handle(ServerPlayer sender, MsgLogisticsOrderC2S msg) {
        LogisticsBridge.order(sender, msg.networkId(), msg.lines(), msg.address());
    }
}
