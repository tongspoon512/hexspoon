package miyucomics.hexcassettes

import dev.hexspoon.neoforge.attachment.HexSpoonAttachments
import miyucomics.hexcassettes.data.CassetteState
import net.minecraft.server.level.ServerPlayer

/**
 * 读取玩家身上的卡带状态附件（NeoForge data attachment）。
 */
val ServerPlayer.cassetteState: CassetteState
    get() = getData(HexSpoonAttachments.CASSETTES).state
