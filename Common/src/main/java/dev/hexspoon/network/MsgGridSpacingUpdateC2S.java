package dev.hexspoon.network;

import at.petrak.hexcasting.common.msgs.IMessage;
import dev.hexspoon.attributes.HexSpoonAttributes;
import dev.hexspoon.grid.GridSpacingState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

import static dev.hexspoon.HexSpoon.id;

/**
 * 客户端调整咒术网格间距后写回该玩家的原版属性 {@code hexspoon:grid_spacing}，
 * 属性自带同步，无需再回传。
 */
public record MsgGridSpacingUpdateC2S(double spacing) implements IMessage {
    public static final Identifier ID = id("grid_spacing/update");

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    public void serialize(FriendlyByteBuf buf) {
        buf.writeDouble(this.spacing);
    }

    public static MsgGridSpacingUpdateC2S deserialize(ByteBuf buffer) {
        var buf = new FriendlyByteBuf(buffer);
        return new MsgGridSpacingUpdateC2S(buf.readDouble());
    }

    public static void handle(ServerPlayer sender, MsgGridSpacingUpdateC2S msg) {
        if (!Double.isFinite(msg.spacing())) {
            return;
        }
        var inst = sender.getAttribute(HexSpoonAttributes.holder(HexSpoonAttributes.GRID_SPACING));
        if (inst != null) {
            inst.setBaseValue(Mth.clamp(msg.spacing(), GridSpacingState.MIN, GridSpacingState.MAX));
        }
    }
}
