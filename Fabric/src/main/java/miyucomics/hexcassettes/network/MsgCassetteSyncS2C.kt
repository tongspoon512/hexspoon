package miyucomics.hexcassettes.network

import at.petrak.hexcasting.common.msgs.IMessage
import miyucomics.hexcassettes.HexCassettes
import miyucomics.hexcassettes.client.CassetteClientStorage
import net.minecraft.network.FriendlyByteBuf
import io.netty.buffer.ByteBuf
import net.minecraft.resources.Identifier

/**
 * 服务端把已拥有的槽位数与所有忙碌磁带的标签同步给客户端。
 */
data class MsgCassetteSyncS2C(val owned: Int, val keys: List<String>) : IMessage {
    override fun getFabricId(): Identifier = ID

    override fun serialize(buf: FriendlyByteBuf) {
        buf.writeInt(owned)
        buf.writeInt(keys.size)
        for (key in keys) {
            buf.writeUtf(key)
        }
    }

    companion object {
        @JvmField
        val ID: Identifier = HexCassettes.id("sync_cassettes")

        private const val MAX_OWNED = 4096

        @JvmStatic
        fun deserialize(buffer: ByteBuf): MsgCassetteSyncS2C {
            val buf = FriendlyByteBuf(buffer)
            val owned = buf.readInt()
            if (owned < 0 || owned > MAX_OWNED) {
                throw IllegalArgumentException("Invalid cassette owned count: $owned")
            }
            val count = buf.readInt()
            // 键数量不能超过已拥有槽位，且每个键至少占 1 字节长度前缀
            if (count < 0 || count > owned || buf.readableBytes() < count) {
                throw IllegalArgumentException("Invalid cassette key count: $count (owned=$owned)")
            }
            val keys = ArrayList<String>(count)
            repeat(count) { keys.add(buf.readUtf(HexCassettes.MAX_LABEL_BYTES)) }
            return MsgCassetteSyncS2C(owned, keys)
        }

        @JvmStatic
        fun handle(msg: MsgCassetteSyncS2C) {
            CassetteClientStorage.applySync(msg.owned, msg.keys)
        }
    }
}
