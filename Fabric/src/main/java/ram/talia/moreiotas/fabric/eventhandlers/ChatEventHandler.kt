package ram.talia.moreiotas.fabric.eventhandlers

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents
import net.minecraft.network.chat.PlayerChatMessage
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import ram.talia.moreiotas.fabric.cc.MoreIotasCardinalComponents
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 缓存玩家最近一条聊天消息，并处理聊天前缀。
 * 开启前缀后，以该前缀开头的消息会被截断前缀并取消发送，剩余内容由 OpChatString 读取。
 */
object ChatEventHandler {
    private val lastMessages = ConcurrentHashMap<UUID, String>()

    @Volatile
    private var lastMessage: String? = null

    fun init() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register { message, player, _ ->
            receiveChat(message, player)
        }
    }

    private fun receiveChat(message: PlayerChatMessage, player: ServerPlayer): Boolean {
        val text = message.signedContent()
        // 空前缀视为未设置，避免 startsWith("") 吞掉全部聊天
        val prefix = MoreIotasCardinalComponents.CHAT_PREFIX_HOLDER.get(player).prefix
            ?.takeIf { it.isNotEmpty() }

        // 任何聊天消息都先更新该玩家自己的缓存，普通聊天不会导致缓存过期
        lastMessages[player.uuid] = text

        if (prefix == null || !text.startsWith(prefix)) {
            lastMessage = text
            return true
        }

        lastMessages[player.uuid] = text.substring(prefix.length)
        return false
    }

    /** 玩家退出时移除其缓存，避免 UUID 映射无限增长。 */
    fun forgetPlayer(player: Player) {
        lastMessages.remove(player.uuid)
    }

    /** 停服/重载时清空全部缓存。 */
    fun clear() {
        lastMessages.clear()
        lastMessage = null
    }

    @JvmStatic
    fun lastMessage(player: Player?, allChat: Boolean): String? =
        if (allChat) lastMessage else player?.let { lastMessages[it.uuid] }
}
