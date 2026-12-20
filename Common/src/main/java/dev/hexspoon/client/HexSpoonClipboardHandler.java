package dev.hexspoon.client;

import dev.hexspoon.api.HexSpoonNetworking;
import dev.hexspoon.network.MsgPullClipboardS2C;
import dev.hexspoon.network.MsgPushClipboardC2S;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * HexParse 的客户端剪贴板回程：读取剪贴板内容并发回服务端。
 */
public final class HexSpoonClipboardHandler {
    private HexSpoonClipboardHandler() {
    }

    private static final Pattern ANGLES = Pattern.compile("(?<=\")[wedsaq]*(?=\")");

    /** 本次会话内已允许读取剪贴板的多人服务器地址。 */
    private static final Set<String> ALLOWED_SERVERS = ConcurrentHashMap.newKeySet();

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
            String payload = code;

            // 单人/局域网自动允许；多人服务器首次拉取需要玩家确认，并在本次会话内记住
            if (!mc.isSingleplayer() && !mc.isLocalServer()) {
                var server = mc.getCurrentServer();
                var address = server != null ? server.ip : "unknown";
                if (!ALLOWED_SERVERS.contains(address)) {
                    mc.setScreen(new ConfirmScreen(allowed -> {
                        mc.setScreen(null);
                        if (allowed) {
                            ALLOWED_SERVERS.add(address);
                            sendCode(msg, payload);
                        }
                    },
                        Component.literal("Allow clipboard access?"),
                        Component.literal("Server " + address
                            + " wants to read your clipboard for /hexParse.")));
                    return;
                }
            }

            sendCode(msg, payload);
        });
    }

    private static void sendCode(MsgPullClipboardS2C msg, String code) {
        // 走 HexSpoon 自己的网络栈，与 MsgPushClipboardC2S 的注册通道一致
        HexSpoonNetworking.sendToServer(
            new MsgPushClipboardC2S(code, msg.rename(), msg.mode()));
    }
}
