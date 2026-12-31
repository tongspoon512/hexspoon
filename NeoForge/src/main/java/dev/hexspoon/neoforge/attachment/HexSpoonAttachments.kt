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

    /** 咒术网格间距（每个玩家单独，随玩家数据保存）。 */
    class GridSpacingData : ValueIOSerializable {
        var spacing: Double = dev.hexspoon.grid.GridSpacingState.DEFAULT

        override fun serialize(output: ValueOutput) {
            output.putDouble(TAG_GRID_SPACING, spacing)
        }

        override fun deserialize(input: ValueInput) {
            spacing = input.getDoubleOr(TAG_GRID_SPACING, dev.hexspoon.grid.GridSpacingState.DEFAULT)
        }
    }

    val GRID_SPACING: AttachmentType<GridSpacingData> =
        AttachmentType.serializable(Supplier { GridSpacingData() }).copyOnDeath().build()

    /** 理智值（每个玩家单独，随玩家数据保存）。 */
    class SanityData : ValueIOSerializable {
        var sanity: Double = 100.0
        var initialized: Boolean = false
        var migrated: Boolean = false
        var lockEndGameTime: Long = 0L

        override fun serialize(output: ValueOutput) {
            output.putDouble(TAG_SANITY, sanity)
            output.putBoolean(TAG_SANITY_INITIALIZED, initialized)
            output.putBoolean(TAG_SANITY_MIGRATED, migrated)
            output.putLong(TAG_SANITY_LOCK_END, lockEndGameTime)
        }

        override fun deserialize(input: ValueInput) {
            sanity = input.getDoubleOr(TAG_SANITY, 100.0)
            initialized = input.getBooleanOr(TAG_SANITY_INITIALIZED, false)
            migrated = input.getBooleanOr(TAG_SANITY_MIGRATED, false)
            lockEndGameTime = input.getLongOr(TAG_SANITY_LOCK_END, 0L)
        }
    }

    val SANITY: AttachmentType<SanityData> =
        AttachmentType.serializable(Supplier { SanityData() }).copyOnDeath().build()

    /** 物流网络绑定（每个玩家单独，随玩家数据保存）。 */
    class LogisticsBindingData : ValueIOSerializable {
        var networkId: String = ""
        var lastAddress: String = ""

        override fun serialize(output: ValueOutput) {
            output.putString(TAG_LOGISTICS_NETWORK, networkId)
            output.putString(TAG_LOGISTICS_ADDRESS, lastAddress)
        }

        override fun deserialize(input: ValueInput) {
            networkId = input.getStringOr(TAG_LOGISTICS_NETWORK, "")
            lastAddress = input.getStringOr(TAG_LOGISTICS_ADDRESS, "")
        }
    }

    val LOGISTICS_BINDING: AttachmentType<LogisticsBindingData> =
        AttachmentType.serializable(Supplier { LogisticsBindingData() }).copyOnDeath().build()

    private const val TAG_CASSETTES = "hexcassettes"
    private const val TAG_CHAT_PREFIX = "moreiotas:prefix"
    private const val TAG_GRID_SPACING = "gridSpacing"
    private const val TAG_SANITY = "sanity"
    private const val TAG_SANITY_INITIALIZED = "initialized"
    private const val TAG_SANITY_MIGRATED = "migrated"
    private const val TAG_SANITY_LOCK_END = "lockEndGameTime"
    private const val TAG_LOGISTICS_NETWORK = "logisticsNetworkId"
    private const val TAG_LOGISTICS_ADDRESS = "logisticsLastAddress"
}
