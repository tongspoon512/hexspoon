package dev.hexspoon.api

import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import ram.talia.moreiotas.api.casting.iota.StringIota
import ram.talia.moreiotas.api.mod.MoreIotasConfig
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * MoreIotas 的成书 iota：把书的每一页读成一个字符串 iota，整体作为字符串列表。
 */
object BookPages {
    @JvmStatic
    fun of(stack: ItemStack): Iota? {
        if (stack.`is`(Items.WRITABLE_BOOK)) {
            val writable = stack.get(DataComponents.WRITABLE_BOOK_CONTENT) ?: return null
            val pages = mutableListOf<Iota>()
            val max = MoreIotasConfig.maxStringLength
            // 与 StringIota 反序列化使用同一长度上限，超限时截断而不是绕过校验
            writable.getPages(false).forEach { pages.add(StringIota.make(it.take(max))) }
            return ListIota(pages)
        }
        if (stack.`is`(Items.WRITTEN_BOOK)) {
            val written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT) ?: return null
            val pages = mutableListOf<Iota>()
            val max = MoreIotasConfig.maxStringLength
            written.getPages(false).forEach { pages.add(StringIota.make(it.string.take(max))) }
            return ListIota(pages)
        }
        return null
    }
}
