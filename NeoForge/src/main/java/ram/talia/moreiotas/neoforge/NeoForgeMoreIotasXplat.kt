package ram.talia.moreiotas.neoforge

import dev.hexspoon.neoforge.attachment.HexSpoonAttachments
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.event.ServerChatEvent
import ram.talia.moreiotas.xplat.IXplatAbstractions
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * MoreIotas 的 NeoForge 平台实现：缓存最近一条聊天消息并处理聊天前缀。
 *
 * 开启前缀后，以该前缀开头的消息会被截断前缀并取消发送，剩余内容由 OpChatString 读取，
 * 与 Fabric 侧 ChatEventHandler 行为一致。
 */
object NeoForgeMoreIotasXplat : IXplatAbstractions {
    private val lastMessages = ConcurrentHashMap<UUID, String>()

    @Volatile
    private var lastMessage: String? = null

    fun receiveChat(event: ServerChatEvent) {
        val player = event.player
        val text = event.rawText
        // 空前缀视为未设置，避免 startsWith("") 吞掉全部聊天
        val prefix = player.getData(HexSpoonAttachments.CHAT_PREFIX).prefix
            ?.takeIf { it.isNotEmpty() }

        // 任何聊天消息都先更新该玩家自己的缓存，普通聊天不会导致缓存过期
        lastMessages[player.uuid] = text

        if (prefix == null || !text.startsWith(prefix)) {
            lastMessage = text
            return
        }

        lastMessages[player.uuid] = text.substring(prefix.length)
        event.isCanceled = true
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

    override fun lastMessage(player: Player?, allChat: Boolean): String? =
        if (allChat) lastMessage else player?.let { lastMessages[it.uuid] }

    override fun getChatPrefix(player: Player?): String? =
        player?.getData(HexSpoonAttachments.CHAT_PREFIX)?.prefix

    override fun setChatPrefix(player: Player, prefix: String?) {
        // 空前缀等价于清除前缀
        player.getData(HexSpoonAttachments.CHAT_PREFIX).prefix = prefix?.takeIf { it.isNotEmpty() }
    }
}
