package dev.hexspoon.api

import at.petrak.hexcasting.common.msgs.IMessage
import net.minecraft.server.level.ServerPlayer

/**
 * 平台无关的网络发送入口。各加载器的入口在初始化时注入具体实现，
 * 这样 Common 侧的代码（例如 /hexParse 命令）不必直接依赖平台模块。
 */
object HexSpoonNetworking {
    interface Platform {
        fun sendToPlayer(player: ServerPlayer, message: IMessage)
        fun sendToServer(message: IMessage)
    }

    @Volatile
    private var platform: Platform? = null

    @JvmStatic
    fun setPlatform(impl: Platform?) {
        platform = impl
    }

    @JvmStatic
    fun sendToPlayer(player: ServerPlayer, message: IMessage) {
        platform?.sendToPlayer(player, message)
    }

    @JvmStatic
    fun sendToServer(message: IMessage) {
        platform?.sendToServer(message)
    }
}
