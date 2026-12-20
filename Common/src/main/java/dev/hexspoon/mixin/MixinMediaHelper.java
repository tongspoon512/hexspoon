package dev.hexspoon.mixin;

import at.petrak.hexcasting.api.addldata.ADMediaHolder;
import at.petrak.hexcasting.api.utils.MediaHelper;
import gay.object.hexdebug.media.PersonalManaHolder;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 让 HexDebug 的个人媒质池参与 HexCasting 的媒质扫描，并保持最高消耗优先级。
 */
@Mixin(MediaHelper.class)
public abstract class MixinMediaHelper {
    @Inject(method = "scanPlayerForMediaStuff", at = @At("RETURN"), cancellable = true)
    private static void hexspoon$addPersonalMedia(ServerPlayer player,
        CallbackInfoReturnable<List<ADMediaHolder>> cir) {
        // 卡带/守护进程施法按文档只能从物品栏与生命值抽取，不得纳入个人媒质池
        if (isCassetteCasting()) {
            return;
        }
        if (!PersonalManaHolder.enablesManaForPlayer(player)) {
            return;
        }
        var holder = PersonalManaHolder.get(player);
        if (holder == null) {
            return;
        }
        var sources = new ArrayList<>(cir.getReturnValue());
        sources.add(holder);
        sources.sort(MediaHelper::compareMediaItem);
        java.util.Collections.reverse(sources);
        cir.setReturnValue(sources);
    }

    /**
     * 通过调用栈判断当前扫描是否来自卡带施法环境。
     * 卡带施法环境在平台模块中，这里用类名前缀识别，避免修改平台代码。
     */
    private static boolean isCassetteCasting() {
        for (StackTraceElement element : Thread.currentThread().getStackTrace()) {
            if (element.getClassName().startsWith("miyucomics.hexcassettes.")) {
                return true;
            }
        }
        return false;
    }
}
