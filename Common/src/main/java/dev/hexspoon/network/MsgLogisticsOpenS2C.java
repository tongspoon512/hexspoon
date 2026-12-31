package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.client.gui.LogisticsClientHooks;
import dev.hexspoon.logistics.EncodedStock;
import dev.hexspoon.logistics.ItemStackCodec;
import dev.hexspoon.logistics.StockEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.hexspoon.HexSpoon.id;

/**
 * 服务端打开「发报机」界面：附带绑定网络 UUID、上次收件地址、在线库存链接数与库存快照。
 */
public record MsgLogisticsOpenS2C(UUID networkId, String address, int contributingLinks,
                                  List<EncodedStock> stocks) implements IMessage {
    public static final Identifier ID = id("logistics/open");
    private static final int MAX_STOCKS = 4096;
    private static final int MAX_ADDRESS = 64;

    public static MsgLogisticsOpenS2C of(ServerPlayer player, UUID networkId, String address,
        int contributingLinks, List<StockEntry> entries) {
        List<EncodedStock> encoded = ItemStackCodec.encodeAll(entries, player.level().registryAccess());
        return new MsgLogisticsOpenS2C(networkId, address == null ? "" : address, contributingLinks, encoded);
    }

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeUUID(networkId);
        buf.writeUtf(address == null ? "" : address, MAX_ADDRESS);
        buf.writeVarInt(contributingLinks);
        int count = Math.min(stocks.size(), MAX_STOCKS);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            EncodedStock stock = stocks.get(i);
            buf.writeNbt(stock.tag());
            buf.writeVarInt(stock.count());
        }
    }

    public static MsgLogisticsOpenS2C deserialize(ByteBuf buffer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(buffer);
        UUID networkId = buf.readUUID();
        String address = buf.readUtf(MAX_ADDRESS);
        int contributingLinks = buf.readVarInt();
        int count = Math.max(0, Math.min(buf.readVarInt(), MAX_STOCKS));
        List<EncodedStock> stocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            CompoundTag tag = buf.readNbt();
            int amount = buf.readVarInt();
            stocks.add(new EncodedStock(tag == null ? new CompoundTag() : tag, amount));
        }
        return new MsgLogisticsOpenS2C(networkId, address, contributingLinks, stocks);
    }

    public static void handle(MsgLogisticsOpenS2C msg) {
        LogisticsClientHooks.openDispatch(msg.networkId(), msg.address(), msg.contributingLinks(), msg.stocks());
    }
}
