package gay.`object`.hexdebug.splicing

import at.petrak.hexcasting.api.casting.iota.Iota
import gay.`object`.hexdebug.splicing.Option.Some

data class UndoStack(
    val stack: MutableList<Entry> = mutableListOf(),
    var index: Int = -1,
) {
    val size get() = stack.size

    private val maxSize = MAX_SIZE

    fun undo(data: SplicingTableData): Boolean = moveTo(index - 1, data)

    fun redo(data: SplicingTableData): Boolean = moveTo(index + 1, data)

    private fun moveTo(newIndex: Int, data: SplicingTableData): Boolean {
        val entry = stack.getOrNull(newIndex) ?: return false
        // 只有真正写入成功才推进索引，避免失败后状态错位
        if (!entry.applyTo(data)) return false
        index = newIndex
        return true
    }

    fun push(entry: Entry) {
        // drop entries from the top of the stack above the current index
        if (index < stack.lastIndex) {
            stack.subList(index + 1, stack.size).clear()
        }

        stack.add(entry)

        // drop entries from the bottom of the stack to enforce the size limit
        if (maxSize > 0 && stack.size > maxSize) {
            stack.subList(0, stack.size - maxSize).clear()
        }

        index = stack.lastIndex
    }

    fun clear() {
        stack.clear()
        index = -1
    }

    data class Entry(
        val list: Option<List<Iota>>,
        val clipboard: Option<Iota?>,
        val selection: Option<Selection?>,
    ) {
        val isNotEmpty = list is Some || clipboard is Some || selection is Some

        fun applyTo(data: SplicingTableData): Boolean {
            when (val entry = list) {
                is Some -> if (!data.writeList(entry.value)) return false
                else -> {}
            }
            when (val entry = clipboard) {
                is Some -> if (!data.writeClipboard(entry.value)) return false
                else -> {}
            }
            when (val entry = selection) {
                is Some -> data.selection = entry.value
                else -> {}
            }
            return true
        }
    }

    companion object {
        const val MAX_SIZE = 64
    }
}
