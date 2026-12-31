package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.client.ClairvoyanceClientState;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

import static dev.hexspoon.HexSpoon.id;

/**
 * 服务端把灵视玩家的状态同步给该玩家本人：当前紫水晶母岩坐标列表与灵视是否激活。
 * 实体方框由客户端按激活状态自行扫描 64 格内的实体绘制，无需服务端下发实体 ID。
 */
public record MsgClairvoyanceS2C(List<BlockPos> positions, boolean active) implements IMessage {
    public static final Identifier ID = id("sanity/clairvoyance");
    private static final int MAX_POSITIONS = 4096;

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        int count = Math.min(positions.size(), MAX_POSITIONS);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeBlockPos(positions.get(i));
        }
        buf.writeBoolean(active);
    }

    public static MsgClairvoyanceS2C deserialize(ByteBuf buffer) {
        var buf = new FriendlyByteBuf(buffer);
        int count = Math.min(buf.readVarInt(), MAX_POSITIONS);
        List<BlockPos> list = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            list.add(buf.readBlockPos());
        }
        boolean active = buf.readBoolean();
        return new MsgClairvoyanceS2C(list, active);
    }

    public static void handle(MsgClairvoyanceS2C msg) {
        ClairvoyanceClientState.setPositions(msg.positions());
        ClairvoyanceClientState.setActive(msg.active());
    }
}
