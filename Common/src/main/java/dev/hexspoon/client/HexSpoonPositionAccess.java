package dev.hexspoon.client;

/**
 * 由 {@code dev.hexspoon.mixin.client.MixinAbstractSoundInstance} 注入到所有音效实例上的鸭子接口，
 * 用于改写 {@code AbstractSoundInstance} 的 protected 坐标字段。
 * <p>
 * 注意：该接口必须放在非 mixin 包下。Mixin 会封存配置中声明的 mixin 包，
 * 包内的非 mixin 类一旦被直接引用就会抛出 {@code IllegalClassLoadError}。
 */
public interface HexSpoonPositionAccess {
    void hexspoon$setPosition(double x, double y, double z);
}
