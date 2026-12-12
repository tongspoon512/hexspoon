package ram.talia.moreiotas.api.mod

import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig

/**
 * MoreIotas 的服务器配置访问层。
 * 配置字段位于 HexSpoon 自己的 `config/hexspoon/server.json`，随本模组的 Cloth 配置界面展示。
 */
object MoreIotasConfig {
    val maxMatrixSize: Int
        get() = HexSpoonConfig.server().maxMatrixSize()

    val maxStringLength: Int
        get() = HexSpoonConfig.server().maxStringLength()

    val setBlockStringCost: Long
        get() = (HexSpoonConfig.server().setBlockStringCost() * MediaConstants.DUST_UNIT).toLong()

    val nameCost: Long
        get() = (HexSpoonConfig.server().nameCost() * MediaConstants.DUST_UNIT).toLong()
}
