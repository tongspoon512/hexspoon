package miyucomics.hexcassettes

import dev.hexspoon.fabric.cc.HexSpoonCardinalComponents
import miyucomics.hexcassettes.data.CassetteState
import net.minecraft.server.level.ServerPlayer

/**
 * 读取玩家身上的卡带状态组件。
 */
val ServerPlayer.cassetteState: CassetteState
    get() = HexSpoonCardinalComponents.CASSETTES.get(this).state
