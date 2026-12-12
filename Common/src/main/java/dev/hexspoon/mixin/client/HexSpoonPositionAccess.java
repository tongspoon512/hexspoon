package dev.hexspoon.mixin.client;

/**
 * 由 {@code MixinAbstractSoundInstance} 注入到所有音效实例上的鸭子接口，
 * 用于改写 {@code AbstractSoundInstance} 的 protected 坐标字段。
 */
public interface HexSpoonPositionAccess {
    void hexspoon$setPosition(double x, double y, double z);
}
