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
}
