package dev.hexspoon.mixin.client;

import at.petrak.hexcasting.client.sound.GridSoundInstance;
import dev.hexspoon.client.gui.HexSpoonSpellcastingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@link GridSoundInstance} 只在 {@code GuiSpellcasting} 打开时保持环境音并跟随鼠标；
 * HexSpoon 的施法界面是自己的类，这里补上同样的处理。
 */
@Mixin(GridSoundInstance.class)
public abstract class MixinGridSoundInstance {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hexspoon$tick(CallbackInfo ci) {
        if (!(Minecraft.getInstance().screen instanceof HexSpoonSpellcastingScreen)) {
            return;
        }
        var self = (GridSoundInstance) (Object) this;
        Player player = self.getPlayer();
        var horizontalPlanarVector = calculateVectorFromPitchAndYaw(player.getXRot() + 90, player.getYRot());
        var verticalPlanarVector = calculateVectorFromPitchAndYaw(player.getXRot(), player.getYRot() + 90);
        var normalVector = calculateVectorFromPitchAndYaw(player.getXRot(), player.getYRot());
        var newPos = player.getEyePosition()
            .add(normalVector)
            .add(horizontalPlanarVector.scale(PAN_SCALE * 2 * (self.getMousePosX() - 0.5)))
            .add(verticalPlanarVector.scale(PAN_SCALE * 2 * (self.getMousePosY() - 0.5)));
        var accessor = (GridSoundInstanceAccessor) (Object) self;
        accessor.hexspoon$setX(newPos.x);
        accessor.hexspoon$setY(newPos.y);
        accessor.hexspoon$setZ(newPos.z);
        ci.cancel();
    }

    private static final double PAN_SCALE = 0.5;

    private static Vec3 calculateVectorFromPitchAndYaw(float pitch, float yaw) {
        float radiansPitch = pitch * Mth.DEG_TO_RAD;
        float radiansYaw = -yaw * Mth.DEG_TO_RAD;
        double xComponent = Mth.cos((double) radiansYaw);
        double zComponent = Mth.sin((double) radiansYaw);
        double azimuthHorizontal = Mth.cos((double) radiansPitch);
        double azimuthVertical = Mth.sin((double) radiansPitch);
        return new Vec3(zComponent * azimuthHorizontal, -azimuthVertical, xComponent * azimuthHorizontal);
    }
}
