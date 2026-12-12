package dev.hexspoon.client;

import at.petrak.hexcasting.common.msgs.MsgPullClipboardS2C;
import at.petrak.hexcasting.common.msgs.MsgPushClipboardC2S;
import at.petrak.hexcasting.xplat.IClientXplatAbstractions;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.regex.Pattern;

/**
 * HexParse 的客户端剪贴板回程：读取剪贴板内容并发回服务端。
 */
public final class HexSpoonClipboardHandler {
    private HexSpoonClipboardHandler() {
    }

    private static final Pattern ANGLES = Pattern.compile("(?<=\")[wedsaq]*(?=\")");

    public static void pullClipboard(MsgPullClipboardS2C msg) {
        var mc = Minecraft.getInstance();
        mc.execute(() -> {
            var code = mc.keyboardHandler.getClipboard();
            if (code == null || code.isBlank()) {
                return;
            }

            if (msg.mode() == MsgPullClipboardS2C.MODE_ANGLES) {
                var parts = new ArrayList<String>();
                var matcher = ANGLES.matcher(code);
                while (matcher.find()) {
                    parts.add("_" + matcher.group());
                }
                if (parts.isEmpty()) {
                    return;
                }
                code = String.join(" ", parts);
            }

            var length = code.getBytes(StandardCharsets.UTF_8).length;
            if (length > MsgPullClipboardS2C.MAX_CODE_LENGTH) {
                var player = mc.player;
                if (player != null) {
                    player.sendSystemMessage(Component.literal(
                        "Clipboard code is too long to send (" + length + " bytes, max "
                            + MsgPullClipboardS2C.MAX_CODE_LENGTH + ")"));
                }
                return;
            }

            IClientXplatAbstractions.INSTANCE.sendPacketToServer(
                new MsgPushClipboardC2S(code, msg.rename(), msg.mode()));
        });
    }
}
