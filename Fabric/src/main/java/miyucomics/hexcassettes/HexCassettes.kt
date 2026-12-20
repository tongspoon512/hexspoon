package miyucomics.hexcassettes

import net.minecraft.resources.Identifier

/**
 * Hexcassettes 移植版：卡带延迟队列。
 *
 * 上游依赖 Hexpose 的 TextIota，本项目改用 MoreIotas 的 StringIota 作为标签。
 */
object HexCassettes {
    const val MOD_ID: String = "hexcassettes"

    /** 卡带标签的 UTF-8 字节上限，与 FriendlyByteBuf.writeUtf 的默认上限一致。 */
    const val MAX_LABEL_BYTES: Int = 32767

    @JvmStatic
    fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)
}
