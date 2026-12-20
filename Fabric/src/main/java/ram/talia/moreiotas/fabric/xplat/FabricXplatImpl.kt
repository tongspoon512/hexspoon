package ram.talia.moreiotas.fabric.xplat

import net.minecraft.world.entity.player.Player
import ram.talia.moreiotas.fabric.cc.MoreIotasCardinalComponents
import ram.talia.moreiotas.fabric.eventhandlers.ChatEventHandler
import ram.talia.moreiotas.xplat.IXplatAbstractions

object FabricXplatImpl : IXplatAbstractions {
    override fun lastMessage(player: Player?, allChat: Boolean): String? =
        ChatEventHandler.lastMessage(player, allChat)

    override fun getChatPrefix(player: Player?): String? =
        player?.let { MoreIotasCardinalComponents.CHAT_PREFIX_HOLDER.get(it).prefix }

    override fun setChatPrefix(player: Player, prefix: String?) {
        // 空前缀等价于清除前缀
        MoreIotasCardinalComponents.CHAT_PREFIX_HOLDER.get(player).setPrefix(prefix?.takeIf { it.isNotEmpty() })
    }
}
