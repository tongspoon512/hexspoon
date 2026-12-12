package dev.hexspoon.mixin.client;

import at.petrak.hexcasting.client.ClientMessageHandlers;
import at.petrak.hexcasting.common.lib.HexSounds;
import at.petrak.hexcasting.common.msgs.MsgNewSpellPatternS2C;
import at.petrak.hexcasting.common.msgs.MsgOpenSpellGuiS2C;
import dev.hexspoon.client.gui.HexSpoonSpellcastingScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让 HexCasting 打开施法界面时改用 HexSpoon 的 Hexcessible 风格界面，
 * 并把服务端的图案更新继续喂给这个界面。
 */
@Mixin(ClientMessageHandlers.class)
public abstract class MixinClientMessageHandlers {
    @Inject(method = "openSpellGui", at = @At("HEAD"), cancellable = true)
    private static void hexspoon$openSpellGui(MsgOpenSpellGuiS2C msg, CallbackInfo ci) {
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            mc.setScreen(new HexSpoonSpellcastingScreen(msg.hand(), msg.patterns(), msg.stack(),
                msg.ravenmind(), msg.parenCount()));
        });
        ci.cancel();
    }

    @Inject(method = "newSpellPattern", at = @At("HEAD"), cancellable = true)
    private static void hexspoon$newSpellPattern(MsgNewSpellPatternS2C self, CallbackInfo ci) {
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            if (self.info().isStackClear()) {
                mc.getSoundManager().stop(HexSounds.CASTING_AMBIANCE.location(), null);
            }
            if (mc.screen instanceof HexSpoonSpellcastingScreen screen) {
                screen.recvServerUpdate(self.info(), self.index());
            }
        });
        ci.cancel();
    }
}
