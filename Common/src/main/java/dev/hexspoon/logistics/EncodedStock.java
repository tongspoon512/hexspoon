package dev.hexspoon.logistics;

import net.minecraft.nbt.CompoundTag;

/**
 * 网络传输用的库存条目：物品栈已按当前注册表编码为 NBT，数量为库存总数。
 */
public record EncodedStock(CompoundTag tag, int count) {
}
