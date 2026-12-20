package dev.hexspoon.neoforge.attachment

import miyucomics.hexcassettes.data.CassetteState
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.common.util.ValueIOSerializable
import java.util.function.Supplier

/**
 * HexSpoon 在 NeoForge 端使用的 data attachment。
 */
object HexSpoonAttachments {
    /** hexcassettes：已拥有的卡带槽位与排队咒术。 */
    class CassetteData : ValueIOSerializable {
        val state: CassetteState = CassetteState()

        override fun serialize(output: ValueOutput) {
            output.store(TAG_CASSETTES, CompoundTag.CODEC, state.serialize())
        }

        override fun deserialize(input: ValueInput) {
            state.load(input.read(TAG_CASSETTES, CompoundTag.CODEC).orElseGet { CompoundTag() })
        }
    }

    val CASSETTES: AttachmentType<CassetteData> =
        AttachmentType.serializable(Supplier { CassetteData() }).copyOnDeath().build()

    /** MoreIotas：聊天前缀。 */
    class ChatPrefixData : ValueIOSerializable {
        var prefix: String? = null

        override fun serialize(output: ValueOutput) {
            prefix?.let { output.putString(TAG_CHAT_PREFIX, it) }
        }

        override fun deserialize(input: ValueInput) {
            prefix = input.getString(TAG_CHAT_PREFIX).orElse(null)
        }
    }

    val CHAT_PREFIX: AttachmentType<ChatPrefixData> =
        AttachmentType.serializable(Supplier { ChatPrefixData() }).copyOnDeath().build()

    private const val TAG_CASSETTES = "hexcassettes"
    private const val TAG_CHAT_PREFIX = "moreiotas:prefix"
}
