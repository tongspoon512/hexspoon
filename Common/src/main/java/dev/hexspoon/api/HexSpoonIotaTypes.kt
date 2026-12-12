package dev.hexspoon.api

import at.petrak.hexcasting.api.casting.area.AreaIota
import at.petrak.hexcasting.api.casting.iota.IotaType
import dev.hexspoon.HexSpoon
import net.minecraft.resources.Identifier
import java.util.function.BiConsumer

/**
 * HexSpoon 自有的 iota 类型。目前只有领域 iota（`hexspoon:area`）。
 */
object HexSpoonIotaTypes {
    @JvmField
    val AREA: IotaType<AreaIota> = AreaIota.TYPE

    @JvmStatic
    fun registerTypes(r: BiConsumer<IotaType<*>, Identifier>) {
        r.accept(AREA, HexSpoon.id("area"))
    }
}
