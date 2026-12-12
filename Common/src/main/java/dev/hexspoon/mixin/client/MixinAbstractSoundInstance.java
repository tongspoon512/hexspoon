package dev.hexspoon.mixin.client;

import dev.hexspoon.client.HexSpoonPositionAccess;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 暴露 {@link AbstractSoundInstance} 的 protected 坐标字段的写入口。
 * 这里直接 mixin 字段的声明类，避免依赖「Mixin 能否 @Shadow 父类成员」的行为。
 */
@Mixin(AbstractSoundInstance.class)
public abstract class MixinAbstractSoundInstance implements HexSpoonPositionAccess {
    @Shadow
    protected double x;
    @Shadow
    protected double y;
    @Shadow
    protected double z;

    @Override
    public void hexspoon$setPosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
