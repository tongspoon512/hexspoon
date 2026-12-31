package dev.hexspoon.neoforge.network

import at.petrak.hexcasting.common.msgs.IMessage
import dev.hexspoon.network.MsgGridSpacingUpdateC2S
import dev.hexspoon.network.MsgLogisticsOpenS2C
import dev.hexspoon.network.MsgLogisticsOrderC2S
import dev.hexspoon.network.MsgLogisticsRefreshC2S
import dev.hexspoon.network.MsgLogisticsStockS2C
import dev.hexspoon.network.MsgPullClipboardS2C
import dev.hexspoon.network.MsgPushClipboardC2S
import dev.hexspoon.neoforge.client.HexSpoonNeoForgeClientPacketHandler
import gay.`object`.hexdebug.networking.MsgSplicingTableActionC2S
import gay.`object`.hexdebug.networking.MsgSplicingTableDrawPatternC2S
import gay.`object`.hexdebug.networking.MsgSplicingTableGetDataC2S
import gay.`object`.hexdebug.networking.MsgSplicingTableNewDataS2C
import gay.`object`.hexdebug.networking.MsgSplicingTableSelectC2S
import gay.`object`.hexdebug.networking.MsgSplicingTableViewC2S
import io.netty.buffer.Unpooled
import miyucomics.hexcassettes.network.MsgCassetteRemoveC2S
import miyucomics.hexcassettes.network.MsgCassetteSyncRequestC2S
import miyucomics.hexcassettes.network.MsgCassetteSyncS2C
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.network.protocol.game.ClientGamePacketListener
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.network.handling.IPayloadContext
import net.neoforged.neoforge.network.handling.IPayloadHandler
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.WeakHashMap

/**
 * HexSpoon 的 NeoForge 网络层：使用独立通道 `hexspoon:main`，避免与 HexCasting 冲突。
 */
object HexSpoonNeoForgePacketHandler {
    private val CHANNEL = Identifier.fromNamespaceAndPath("hexspoon", "main")
    val TYPE = CustomPacketPayload.Type<HexPayload>(CHANNEL)

    // 单包载荷上限，防止异常客户端声明超大数组
    private const val MAX_PAYLOAD_BYTES = 4 * 1024 * 1024

    class HexPayload(val id: Identifier, val data: ByteArray) : CustomPacketPayload {
        override fun type(): CustomPacketPayload.Type<HexPayload> = TYPE
    }

    private val CODEC: StreamCodec<RegistryFriendlyByteBuf, HexPayload> =
        object : StreamCodec<RegistryFriendlyByteBuf, HexPayload> {
            override fun decode(buf: RegistryFriendlyByteBuf): HexPayload =
                HexPayload(buf.readIdentifier(), buf.readByteArray(MAX_PAYLOAD_BYTES))

            override fun encode(buf: RegistryFriendlyByteBuf, value: HexPayload) {
                buf.writeIdentifier(value.id)
                buf.writeByteArray(value.data)
            }
        }

    private typealias Decoder = (FriendlyByteBuf) -> IMessage

    // C2S 白名单：服务端只接受这些 id，避免把 S2C 类型交给 serverbound 解码
    private val C2S_DECODERS: Map<Identifier, Decoder> = mapOf(
        MsgSplicingTableGetDataC2S.ID to { MsgSplicingTableGetDataC2S.deserialize(it) },
        MsgSplicingTableSelectC2S.ID to { MsgSplicingTableSelectC2S.deserialize(it) },
        MsgSplicingTableViewC2S.ID to { MsgSplicingTableViewC2S.deserialize(it) },
        MsgSplicingTableActionC2S.ID to { MsgSplicingTableActionC2S.deserialize(it) },
        MsgSplicingTableDrawPatternC2S.ID to { MsgSplicingTableDrawPatternC2S.deserialize(it) },
        MsgPushClipboardC2S.ID to { MsgPushClipboardC2S.deserialize(it) },
        MsgCassetteRemoveC2S.ID to { MsgCassetteRemoveC2S.deserialize(it) },
        MsgCassetteSyncRequestC2S.ID to { MsgCassetteSyncRequestC2S.deserialize(it) },
        MsgGridSpacingUpdateC2S.ID to { MsgGridSpacingUpdateC2S.deserialize(it) },
        MsgLogisticsRefreshC2S.ID to { MsgLogisticsRefreshC2S.deserialize(it) },
        MsgLogisticsOrderC2S.ID to { MsgLogisticsOrderC2S.deserialize(it) },
        pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S.ID to {
            pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S.deserialize(it)
        },
    )

    // S2C 白名单：客户端只解码这些下行类型
    private val S2C_DECODERS: Map<Identifier, Decoder> = mapOf(
        MsgSplicingTableNewDataS2C.ID to { MsgSplicingTableNewDataS2C.deserialize(it) },
        MsgPullClipboardS2C.ID to { MsgPullClipboardS2C.deserialize(it) },
        MsgCassetteSyncS2C.ID to { MsgCassetteSyncS2C.deserialize(it) },
        dev.hexspoon.network.MsgSanitySyncS2C.ID to { dev.hexspoon.network.MsgSanitySyncS2C.deserialize(it) },
        dev.hexspoon.network.MsgClairvoyanceS2C.ID to { dev.hexspoon.network.MsgClairvoyanceS2C.deserialize(it) },
        MsgLogisticsOpenS2C.ID to { MsgLogisticsOpenS2C.deserialize(it) },
        MsgLogisticsStockS2C.ID to { MsgLogisticsStockS2C.deserialize(it) },
    )

    fun init(modBus: IEventBus) {
        modBus.addListener(RegisterPayloadHandlersEvent::class.java) { event ->
            val registrar = event.registrar("1")
            val serverHandler = IPayloadHandler<HexPayload> { payload, ctx -> handleServerbound(payload, ctx) }
            if (FMLEnvironment.getDist().isClient) {
                registrar.playBidirectional(TYPE, CODEC, serverHandler, HexSpoonNeoForgeClientPacketHandler.HANDLER)
            } else {
                registrar.playToServer(TYPE, CODEC, serverHandler)
            }
        }
    }

    private fun decode(payload: HexPayload, decoders: Map<Identifier, Decoder>): IMessage? {
        val decoder = decoders[payload.id] ?: return null
        if (payload.data.size > MAX_PAYLOAD_BYTES) return null
        return try {
            decoder(FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data)))
        } catch (e: Exception) {
            // 畸形载荷直接忽略，避免异常数据触发服务端/客户端崩溃
            null
        }
    }

    private fun handleServerbound(payload: HexPayload, ctx: IPayloadContext) {
        ctx.enqueueWork {
            val player = ctx.player() as? ServerPlayer ?: return@enqueueWork
            // 只在主线程按 C2S 白名单解码
            val msg = decode(payload, C2S_DECODERS) ?: return@enqueueWork
            when (msg) {
                is MsgSplicingTableGetDataC2S -> MsgSplicingTableGetDataC2S.handle(player)
                is MsgSplicingTableSelectC2S -> MsgSplicingTableSelectC2S.handle(player, msg)
                is MsgSplicingTableViewC2S -> MsgSplicingTableViewC2S.handle(player, msg)
                is MsgSplicingTableActionC2S -> MsgSplicingTableActionC2S.handle(player, msg)
                is MsgSplicingTableDrawPatternC2S -> MsgSplicingTableDrawPatternC2S.handle(player, msg)
                is MsgPushClipboardC2S -> if (allowClipboardPush(player, msg)) {
                    MsgPushClipboardC2S.handle(player, msg)
                }
                is MsgCassetteRemoveC2S -> MsgCassetteRemoveC2S.handle(player, msg)
                is MsgCassetteSyncRequestC2S -> MsgCassetteSyncRequestC2S.handle(player)
                is MsgGridSpacingUpdateC2S -> MsgGridSpacingUpdateC2S.handle(player, msg)
                is MsgLogisticsRefreshC2S -> MsgLogisticsRefreshC2S.handle(player, msg)
                is MsgLogisticsOrderC2S -> MsgLogisticsOrderC2S.handle(player, msg)
                is pub.pigeon.yggdyy.hexcreating.network.MsgBossPonderFinaleC2S ->
                    pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossSummon.handlePonderFinale(player)
            }
        }
    }

    // 剪贴板回传的保守限频与长度限制（隐私/防滥用加固）
    private const val CLIPBOARD_PUSH_COOLDOWN_MS = 250L
    private val clipboardPushTimes: MutableMap<ServerPlayer, Long> =
        Collections.synchronizedMap(WeakHashMap())

    private fun allowClipboardPush(player: ServerPlayer, msg: MsgPushClipboardC2S): Boolean {
        val bytes = msg.code().toByteArray(StandardCharsets.UTF_8).size
        if (bytes > MsgPullClipboardS2C.MAX_CODE_LENGTH) {
            return false
        }
        val now = System.currentTimeMillis()
        synchronized(clipboardPushTimes) {
            val last = clipboardPushTimes[player]
            if (last != null && now - last < CLIPBOARD_PUSH_COOLDOWN_MS) {
                return false
            }
            clipboardPushTimes[player] = now
        }
        return true
    }

    fun dispatchClientbound(msg: IMessage) {
        when (msg) {
            is MsgSplicingTableNewDataS2C -> MsgSplicingTableNewDataS2C.handle(msg)
            is MsgPullClipboardS2C -> MsgPullClipboardS2C.handle(msg)
            is MsgCassetteSyncS2C -> MsgCassetteSyncS2C.handle(msg)
            is dev.hexspoon.network.MsgSanitySyncS2C -> dev.hexspoon.network.MsgSanitySyncS2C.handle(msg)
            is dev.hexspoon.network.MsgClairvoyanceS2C -> dev.hexspoon.network.MsgClairvoyanceS2C.handle(msg)
            is MsgLogisticsOpenS2C -> MsgLogisticsOpenS2C.handle(msg)
            is MsgLogisticsStockS2C -> MsgLogisticsStockS2C.handle(msg)
        }
    }

    fun unwrap(payload: HexPayload): IMessage? = decode(payload, S2C_DECODERS)

    fun wrap(message: IMessage): HexPayload {
        val buf = FriendlyByteBuf(Unpooled.buffer())
        try {
            message.serialize(buf)
            val bytes = ByteArray(buf.readableBytes())
            buf.readBytes(bytes)
            return HexPayload(message.getFabricId(), bytes)
        } finally {
            buf.release()
        }
    }

    fun sendToPlayer(player: ServerPlayer, message: IMessage) {
        PacketDistributor.sendToPlayer(player, wrap(message))
    }

    fun sendToServer(message: IMessage) {
        dev.hexspoon.neoforge.client.HexSpoonNeoForgeClientPacketSender.send(wrap(message))
    }

    @Suppress("UNCHECKED_CAST")
    fun toVanillaClientboundPacket(message: IMessage): Packet<ClientGamePacketListener> =
        ClientboundCustomPayloadPacket(wrap(message)) as Packet<ClientGamePacketListener>
}
