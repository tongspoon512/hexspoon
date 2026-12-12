package dev.hexspoon.mixin.client;

import at.petrak.hexcasting.client.sound.GridSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露 {@code AbstractSoundInstance} 的 protected 坐标字段，供音效 mixin 调整声源位置。
 */
@Mixin(GridSoundInstance.class)
public interface GridSoundInstanceAccessor {
    @Accessor("x")
    void hexspoon$setX(double value);

    @Accessor("y")
    void hexspoon$setY(double value);

    @Accessor("z")
    void hexspoon$setZ(double value);
}
