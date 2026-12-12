package dev.hexspoon.neoforge.client

import dev.hexspoon.neoforge.network.HexSpoonNeoForgePacketHandler
import net.neoforged.neoforge.network.handling.IPayloadHandler

/**
 * 仅在物理客户端加载：把下行载荷切回主线程后交给客户端处理逻辑。
 */
object HexSpoonNeoForgeClientPacketHandler {
    val HANDLER = IPayloadHandler<HexSpoonNeoForgePacketHandler.HexPayload> { payload, ctx ->
        HexSpoonNeoForgePacketHandler.unwrap(payload)?.let { msg ->
            ctx.enqueueWork { HexSpoonNeoForgePacketHandler.dispatchClientbound(msg) }
        }
    }
}
