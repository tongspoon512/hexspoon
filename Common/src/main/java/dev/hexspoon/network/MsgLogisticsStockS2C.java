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
 * 服务端刷新发报机界面的库存快照。
 */
public record MsgLogisticsStockS2C(UUID networkId, int contributingLinks,
                                   List<EncodedStock> stocks) implements IMessage {
    public static final Identifier ID = id("logistics/stock");
    private static final int MAX_STOCKS = 4096;

    public static MsgLogisticsStockS2C of(ServerPlayer player, UUID networkId, int contributingLinks,
        List<StockEntry> entries) {
        List<EncodedStock> encoded = ItemStackCodec.encodeAll(entries, player.level().registryAccess());
        return new MsgLogisticsStockS2C(networkId, contributingLinks, encoded);
    }

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeUUID(networkId);
        buf.writeVarInt(contributingLinks);
        int count = Math.min(stocks.size(), MAX_STOCKS);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            EncodedStock stock = stocks.get(i);
            buf.writeNbt(stock.tag());
            buf.writeVarInt(stock.count());
        }
    }

    public static MsgLogisticsStockS2C deserialize(ByteBuf buffer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(buffer);
        UUID networkId = buf.readUUID();
        int contributingLinks = buf.readVarInt();
        int count = Math.max(0, Math.min(buf.readVarInt(), MAX_STOCKS));
        List<EncodedStock> stocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            CompoundTag tag = buf.readNbt();
            int amount = buf.readVarInt();
            stocks.add(new EncodedStock(tag == null ? new CompoundTag() : tag, amount));
        }
        return new MsgLogisticsStockS2C(networkId, contributingLinks, stocks);
    }

    public static void handle(MsgLogisticsStockS2C msg) {
        LogisticsClientHooks.updateStock(msg.networkId(), msg.contributingLinks(), msg.stocks());
    }
}
