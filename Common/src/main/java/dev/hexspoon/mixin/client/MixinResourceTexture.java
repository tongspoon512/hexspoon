package dev.hexspoon.mixin.client;

import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.1 将进度背景等 ClientAsset 贴图字段改为资源 id，并自动拼接 textures/&lt;path&gt;.png。
 * 部分旧模组（如 HexCasting 0.11.4）仍写入完整贴图路径（textures/...png），会被拼成
 * textures/textures/...png.png 而显示为缺失贴图；这里识别旧格式并直接还原为原贴图路径。
 */
@Mixin(ClientAsset.ResourceTexture.class)
public abstract class MixinResourceTexture {
    @Inject(method = "texturePath", at = @At("HEAD"), cancellable = true)
    private void hexspoon$fixLegacyTexturePath(CallbackInfoReturnable<Identifier> cir) {
        ClientAsset.ResourceTexture self = (ClientAsset.ResourceTexture) (Object) this;
        Identifier id = self.id();
        String path = id.getPath();
        if (path.startsWith("textures/") && path.endsWith(".png")) {
            cir.setReturnValue(id);
        }
    }
}
