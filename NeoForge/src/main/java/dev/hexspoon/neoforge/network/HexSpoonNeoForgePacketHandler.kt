package dev.hexspoon.neoforge.network

import at.petrak.hexcasting.common.msgs.IMessage
import at.petrak.hexcasting.common.msgs.MsgPullClipboardS2C
import at.petrak.hexcasting.common.msgs.MsgPushClipboardC2S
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

/**
 * HexSpoon 的 NeoForge 网络层：使用独立通道 `hexspoon:main`，避免与 HexCasting 冲突。
 */
object HexSpoonNeoForgePacketHandler {
    private val CHANNEL = Identifier.fromNamespaceAndPath("hexspoon", "main")
    val TYPE = CustomPacketPayload.Type<HexPayload>(CHANNEL)

    class HexPayload(val id: Identifier, val data: ByteArray) : CustomPacketPayload {
        override fun type(): CustomPacketPayload.Type<HexPayload> = TYPE
    }

    private val CODEC: StreamCodec<RegistryFriendlyByteBuf, HexPayload> =
        object : StreamCodec<RegistryFriendlyByteBuf, HexPayload> {
            override fun decode(buf: RegistryFriendlyByteBuf): HexPayload =
                HexPayload(buf.readIdentifier(), buf.readByteArray())

            override fun encode(buf: RegistryFriendlyByteBuf, value: HexPayload) {
                buf.writeIdentifier(value.id)
                buf.writeByteArray(value.data)
            }
        }

    private typealias Decoder = (FriendlyByteBuf) -> IMessage

    private val DECODERS: Map<Identifier, Decoder> = mapOf(
        MsgSplicingTableGetDataC2S.ID to { MsgSplicingTableGetDataC2S.deserialize(it) },
        MsgSplicingTableSelectC2S.ID to { MsgSplicingTableSelectC2S.deserialize(it) },
        MsgSplicingTableViewC2S.ID to { MsgSplicingTableViewC2S.deserialize(it) },
        MsgSplicingTableActionC2S.ID to { MsgSplicingTableActionC2S.deserialize(it) },
        MsgSplicingTableDrawPatternC2S.ID to { MsgSplicingTableDrawPatternC2S.deserialize(it) },
        MsgSplicingTableNewDataS2C.ID to { MsgSplicingTableNewDataS2C.deserialize(it) },
        MsgPullClipboardS2C.ID to { MsgPullClipboardS2C.deserialize(it) },
        MsgPushClipboardC2S.ID to { MsgPushClipboardC2S.deserialize(it) },
        MsgCassetteSyncS2C.ID to { MsgCassetteSyncS2C.deserialize(it) },
        MsgCassetteRemoveC2S.ID to { MsgCassetteRemoveC2S.deserialize(it) },
        MsgCassetteSyncRequestC2S.ID to { MsgCassetteSyncRequestC2S.deserialize(it) },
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

    private fun decode(payload: HexPayload): IMessage? {
        val decoder = DECODERS[payload.id] ?: return null
        return decoder(FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data)))
    }

    private fun handleServerbound(payload: HexPayload, ctx: IPayloadContext) {
        val msg = decode(payload) ?: return
        ctx.enqueueWork {
            val player = ctx.player() as? ServerPlayer ?: return@enqueueWork
            when (msg) {
                is MsgSplicingTableGetDataC2S -> MsgSplicingTableGetDataC2S.handle(player)
                is MsgSplicingTableSelectC2S -> MsgSplicingTableSelectC2S.handle(player, msg)
                is MsgSplicingTableViewC2S -> MsgSplicingTableViewC2S.handle(player, msg)
                is MsgSplicingTableActionC2S -> MsgSplicingTableActionC2S.handle(player, msg)
                is MsgSplicingTableDrawPatternC2S -> MsgSplicingTableDrawPatternC2S.handle(player, msg)
                is MsgPushClipboardC2S -> MsgPushClipboardC2S.handle(player, msg)
                is MsgCassetteRemoveC2S -> MsgCassetteRemoveC2S.handle(player, msg)
                is MsgCassetteSyncRequestC2S -> MsgCassetteSyncRequestC2S.handle(player)
            }
        }
    }

    fun dispatchClientbound(msg: IMessage) {
        when (msg) {
            is MsgSplicingTableNewDataS2C -> MsgSplicingTableNewDataS2C.handle(msg)
            is MsgPullClipboardS2C -> MsgPullClipboardS2C.handle(msg)
            is MsgCassetteSyncS2C -> MsgCassetteSyncS2C.handle(msg)
        }
    }

    fun unwrap(payload: HexPayload): IMessage? = decode(payload)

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
