package ram.talia.moreiotas.xplat

import net.minecraft.world.entity.player.Player

/**
 * MoreIotas 需要的平台能力。单 jar 架构下由 Fabric 侧在初始化时替换 [INSTANCE]。
 */
interface IXplatAbstractions {
    /**
     * 读取最近一条聊天消息。
     * [allChat] 为 true 时取全服最近一条；否则只取指定 [player] 自己的缓存，
     * 玩家为空时返回 null，不再回落到全局消息。
     */
    fun lastMessage(player: Player?, allChat: Boolean): String?

    fun getChatPrefix(player: Player?): String?

    fun setChatPrefix(player: Player, prefix: String?)

    companion object {
        @Volatile
        var INSTANCE: IXplatAbstractions = Noop
    }
}

private object Noop : IXplatAbstractions {
    override fun lastMessage(player: Player?, allChat: Boolean): String? = null
    override fun getChatPrefix(player: Player?): String? = null
    override fun setChatPrefix(player: Player, prefix: String?) {}
}
