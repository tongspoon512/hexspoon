package dev.hexspoon.client

import at.petrak.hexcasting.client.gui.GridSpacingScreen
import net.minecraft.client.Minecraft

/**
 * 仅客户端使用的钩子：服务端不会验证/初始化本类，因此可以安全地从 common 侧调用。
 */
object HexSpoonClientHooks {
    @JvmStatic
    fun openGridSpacing() {
        Minecraft.getInstance().setScreen(GridSpacingScreen())
    }
}
