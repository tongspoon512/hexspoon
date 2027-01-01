package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.client.SanityClientState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import static dev.hexspoon.HexSpoon.id;

/**
 * 服务端把该玩家本人的失神/冷却剩余时间与 HUD 表现快照同步给客户端。
 * 理智值与上限由原版属性 {@code hexspoon:sanity} / {@code hexspoon:sanity_max} 自动同步。
 * <p>
 * {@code bannerKind}：{@code 0} 普通同步（不清除也不重置当前字幕）、{@code 1} 失神字幕、
 * {@code 2} 无量空处字幕、{@code 3} 濒裂字幕。字幕文字由客户端按编号在本地用语言键解析。
 */
public record MsgSanitySyncS2C(
    float lockRemainingSeconds,
    float calmCooldownRemainingSeconds,
    byte clientFlags,
    byte numberFormatOrdinal,
    byte anchorOrdinal,
    int hudBarWidth,
    int hudBarLength,
    int hudOffsetX,
    int hudOffsetY,
    float visualIntensity,
    float shieldRemainingSeconds,
    byte bannerKind,
    float burnRemainingSeconds,
    float flowRemainingSeconds,
    float shieldDurabilityFraction
) implements IMessage {
    public static final Identifier ID = id("sanity/sync");

    public static final byte FLAG_ENABLED = 1;
    public static final byte FLAG_HUD_ENABLED = 2;
    public static final byte FLAG_HUD_SHOW_NUMBER = 4;
    public static final byte FLAG_HUD_SHOW_IN_CREATIVE = 8;
    public static final byte FLAG_VULNERABLE = 16;

    public static final byte BANNER_NONE = 0;
    public static final byte BANNER_BREACH = 1;
    public static final byte BANNER_COLOUR = 2;
    public static final byte BANNER_FRACTURE = 3;
    public static final byte BANNER_DREAM_1 = 4;
    public static final byte BANNER_DREAM_2 = 5;
    public static final byte BANNER_DREAM_3 = 6;

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeFloat(this.lockRemainingSeconds);
        buf.writeFloat(this.calmCooldownRemainingSeconds);
        buf.writeByte(this.clientFlags);
        buf.writeByte(this.numberFormatOrdinal);
        buf.writeByte(this.anchorOrdinal);
        buf.writeInt(this.hudBarWidth);
        buf.writeInt(this.hudBarLength);
        buf.writeInt(this.hudOffsetX);
        buf.writeInt(this.hudOffsetY);
        buf.writeFloat(this.visualIntensity);
        buf.writeFloat(this.shieldRemainingSeconds);
        buf.writeByte(this.bannerKind);
        buf.writeFloat(this.burnRemainingSeconds);
        buf.writeFloat(this.flowRemainingSeconds);
        buf.writeFloat(this.shieldDurabilityFraction);
    }

    public static MsgSanitySyncS2C deserialize(ByteBuf buffer) {
        var buf = new FriendlyByteBuf(buffer);
        return new MsgSanitySyncS2C(
            buf.readFloat(),
            buf.readFloat(),
            buf.readByte(),
            buf.readByte(),
            buf.readByte(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readByte(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat()
        );
    }

    public static void handle(MsgSanitySyncS2C msg) {
        SanityClientState.applySync(msg);
    }
}
