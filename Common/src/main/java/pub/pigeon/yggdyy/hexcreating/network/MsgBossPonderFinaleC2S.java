package pub.pigeon.yggdyy.hexcreating.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

/**
 * 客户端看到思维之匙 Ponder 最后一幕时发送的空载荷 C2S 包。
 */
public record MsgBossPonderFinaleC2S() implements IMessage {
    public static final Identifier ID =
        Identifier.fromNamespaceAndPath("hexcreating", "boss/ponder_finale");

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
    }

    public static MsgBossPonderFinaleC2S deserialize(ByteBuf buffer) {
        return new MsgBossPonderFinaleC2S();
    }
}
