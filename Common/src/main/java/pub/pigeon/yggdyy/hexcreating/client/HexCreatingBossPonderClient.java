package pub.pigeon.yggdyy.hexcreating.client;

import dev.hexspoon.api.HexSpoonNetworking;
import net.minecraft.client.Minecraft;
import pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S;

/**
 * 记录 Ponder 会话状态：看到最后一幕时向服务端发送一次召唤判定包。
 */
public final class HexCreatingBossPonderClient {
    private static boolean notified = false;

    private HexCreatingBossPonderClient() {
    }

    public static void tick(Minecraft mc) {
        if (mc.screen == null || !mc.screen.getClass().getName().contains("PonderUI")) {
            notified = false;
        }
    }

    public static void notifyFinaleReached() {
        if (notified) {
            return;
        }
        notified = true;
        HexSpoonNetworking.sendToServer(new MsgBossPonderFinaleC2S());
    }
}
