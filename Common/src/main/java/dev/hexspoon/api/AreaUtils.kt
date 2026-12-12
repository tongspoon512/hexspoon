package at.petrak.hexcasting.api.casting

import at.petrak.hexcasting.api.casting.area.AreaIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs

/**
 * HexSpoon 的领域 iota 参数读取扩展（原本并入 HexCasting 的 OperatorUtils）。
 */
fun List<Iota>.getArea(idx: Int, argc: Int = 0): AreaIota {
    val x = this.getOrElse(idx) { throw MishapNotEnoughArgs(idx + 1, this.size) }
    if (x is AreaIota) {
        return x
    } else {
        throw MishapInvalidIota.ofType(x, if (argc == 0) idx else argc - (idx + 1), "area")
    }
}
