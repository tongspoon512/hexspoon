package dev.hexspoon.neoforge.client

import dev.hexspoon.neoforge.network.HexSpoonNeoForgePacketHandler
import net.neoforged.neoforge.client.network.ClientPacketDistributor

/**
 * 客户端发送器。只在物理客户端加载。
 */
object HexSpoonNeoForgeClientPacketSender {
    fun send(payload: HexSpoonNeoForgePacketHandler.HexPayload) {
        ClientPacketDistributor.sendToServer(payload)
    }
}
