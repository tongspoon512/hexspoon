package dev.hexspoon.logistics;

import net.minecraft.world.item.ItemStack;

/**
 * 一条库存记录：规范化的物品模板（数量固定为 1）与库存总数。
 */
public record StockEntry(ItemStack stack, int count) {
    public StockEntry {
        stack = stack == null ? ItemStack.EMPTY : stack.copyWithCount(1);
        count = Math.max(0, count);
    }
}
