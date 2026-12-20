package gay.`object`.hexdebug.networking

import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.common.msgs.IMessage
import gay.`object`.hexdebug.HexDebug
import gay.`object`.hexdebug.client.HexDebugClientHandlers
import gay.`object`.hexdebug.gui.splicing.SplicingTableMenu
import gay.`object`.hexdebug.splicing.SplicingTableAction
import gay.`object`.hexdebug.splicing.SplicingTableClientView
import io.netty.buffer.ByteBuf
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer

// 网络包大小与计数上限，避免异常载荷触发无界分配
private const val MAX_SPLICING_LIST_ENTRIES = 4096
private const val MAX_SPLICING_NBT_BYTES = 2 * 1024 * 1024
private const val MAX_PATTERN_NBT_BYTES = 8192

private fun FriendlyByteBuf.requireReadable(minBytes: Int, what: String) {
    if (readableBytes() < minBytes) {
        throw IllegalArgumentException("Truncated $what packet: ${readableBytes()} < $minBytes")
    }
}

private fun FriendlyByteBuf.readBoundedNbt(maxBytes: Int): CompoundTag? {
    if (readableBytes() <= 0) return null
    return readNbt(NbtAccounter.create(maxBytes.toLong())) as? CompoundTag
}

class MsgSplicingTableGetDataC2S : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {}

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/get_data")

        @JvmStatic
        fun deserialize(@Suppress("UNUSED_PARAMETER") buffer: ByteBuf) = MsgSplicingTableGetDataC2S()

        @JvmStatic
        fun handle(player: ServerPlayer) {
            val menu = player.containerMenu as? SplicingTableMenu ?: return
            if (!menu.stillValid(player)) return
            menu.sendData(player)
        }
    }
}

class MsgSplicingTableSelectC2S(
    val index: Int,
    val hasShiftDown: Boolean,
    val isIota: Boolean,
) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        buf.writeVarInt(index)
        buf.writeBoolean(hasShiftDown)
        buf.writeBoolean(isIota)
    }

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/select")

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgSplicingTableSelectC2S {
            val buf = FriendlyByteBuf(buffer)
            buf.requireReadable(3, "splicing_table/select")
            return MsgSplicingTableSelectC2S(buf.readVarInt(), buf.readBoolean(), buf.readBoolean())
        }

        @JvmStatic
        fun handle(player: ServerPlayer, msg: MsgSplicingTableSelectC2S) {
            val menu = player.containerMenu as? SplicingTableMenu ?: return
            if (!menu.stillValid(player)) return
            menu.table?.selectIndex(msg.index, msg.hasShiftDown, msg.isIota)
        }
    }
}

class MsgSplicingTableViewC2S(val delta: Int) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        buf.writeVarInt(delta)
    }

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/view")

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgSplicingTableViewC2S {
            val buf = FriendlyByteBuf(buffer)
            buf.requireReadable(1, "splicing_table/view")
            return MsgSplicingTableViewC2S(buf.readVarInt())
        }

        @JvmStatic
        fun handle(player: ServerPlayer, msg: MsgSplicingTableViewC2S) {
            val menu = player.containerMenu as? SplicingTableMenu ?: return
            if (!menu.stillValid(player)) return
            menu.table?.scrollView(msg.delta)
        }
    }
}

class MsgSplicingTableActionC2S(val action: SplicingTableAction) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        buf.writeVarInt(action.ordinal)
    }

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/action")

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgSplicingTableActionC2S {
            val buf = FriendlyByteBuf(buffer)
            buf.requireReadable(1, "splicing_table/action")
            val ordinal = buf.readVarInt()
            return MsgSplicingTableActionC2S(
                SplicingTableAction.entries.getOrNull(ordinal) ?: SplicingTableAction.SELECT_NONE
            )
        }

        @JvmStatic
        fun handle(player: ServerPlayer, msg: MsgSplicingTableActionC2S) {
            val menu = player.containerMenu as? SplicingTableMenu ?: return
            if (!menu.stillValid(player)) return
            menu.table?.runAction(msg.action, player)
            menu.sendData(player)
        }
    }
}

class MsgSplicingTableDrawPatternC2S(val pattern: HexPattern) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        buf.writeNbt(pattern.serializeToNBT())
    }

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/draw_pattern")

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgSplicingTableDrawPatternC2S {
            val buf = FriendlyByteBuf(buffer)
            if (buf.readableBytes() <= 0 || buf.readableBytes() > MAX_PATTERN_NBT_BYTES) {
                throw IllegalArgumentException("Invalid pattern payload size: ${buf.readableBytes()}")
            }
            val tag = buf.readNbt(NbtAccounter.create(MAX_PATTERN_NBT_BYTES.toLong())) as? CompoundTag
                ?: throw IllegalArgumentException("Missing pattern NBT")
            if (!HexPattern.isPattern(tag)) {
                throw IllegalArgumentException("Malformed pattern NBT")
            }
            return MsgSplicingTableDrawPatternC2S(HexPattern.fromNBT(tag))
        }

        @JvmStatic
        fun handle(player: ServerPlayer, msg: MsgSplicingTableDrawPatternC2S) {
            val menu = player.containerMenu as? SplicingTableMenu ?: return
            if (!menu.stillValid(player)) return
            menu.table?.drawPattern(player, msg.pattern)
            menu.sendData(player)
        }
    }
}

class MsgSplicingTableNewDataS2C(val data: SplicingTableClientView) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        val list = data.list
        buf.writeBoolean(list != null)
        if (list != null) {
            buf.writeVarInt(list.size)
            for (tag in list) {
                buf.writeBoolean(tag != null)
                if (tag != null) {
                    buf.writeNbt(tag)
                }
            }
        }
        buf.writeBoolean(data.clipboard != null)
        data.clipboard?.let { buf.writeNbt(it) }
        buf.writeBoolean(data.isListWritable)
        buf.writeBoolean(data.isClipboardWritable)
        buf.writeVarInt(data.undoSize)
        buf.writeVarInt(data.undoIndex)
    }

    companion object {
        @JvmField
        val ID: Identifier = HexDebug.id("splicing_table/new_data")

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgSplicingTableNewDataS2C {
            val buf = FriendlyByteBuf(buffer)
            val list: List<CompoundTag?>? = if (buf.readBoolean()) {
                val count = buf.readVarInt()
                if (count < 0 || count > MAX_SPLICING_LIST_ENTRIES) {
                    throw IllegalArgumentException("Invalid splicing list count: $count")
                }
                // 每个条目至少占 1 字节存在标记
                if (buf.readableBytes() < count) {
                    throw IllegalArgumentException("Truncated splicing list: ${buf.readableBytes()} < $count")
                }
                List(count) {
                    if (buf.readBoolean()) buf.readBoundedNbt(MAX_SPLICING_NBT_BYTES) else null
                }
            } else {
                null
            }
            val clipboard: CompoundTag? = if (buf.readBoolean()) {
                buf.readBoundedNbt(MAX_SPLICING_NBT_BYTES)
            } else {
                null
            }
            val isListWritable = buf.readBoolean()
            val isClipboardWritable = buf.readBoolean()
            val undoSize = buf.readVarInt()
            val undoIndex = buf.readVarInt()
            return MsgSplicingTableNewDataS2C(
                SplicingTableClientView(
                    list = list,
                    clipboard = clipboard,
                    isListWritable = isListWritable,
                    isClipboardWritable = isClipboardWritable,
                    undoSize = undoSize,
                    undoIndex = undoIndex,
                )
            )
        }

        @JvmStatic
        fun handle(msg: MsgSplicingTableNewDataS2C) {
            HexDebugClientHandlers.receiveSplicingTableData(msg)
        }
    }
}
