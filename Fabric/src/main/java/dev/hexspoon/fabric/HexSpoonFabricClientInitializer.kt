package dev.hexspoon.fabric

import dev.drtheo.spellwheel.client.SpellWheelClient
import dev.drtheo.spellwheel.client.SpellbookHintRenderer
import dev.hexspoon.HexSpoon
import dev.hexspoon.fabric.client.HexSpoonKeybinds
import dev.hexspoon.fabric.network.HexSpoonPacketHandler
import gay.`object`.hexdebug.HexDebugRegistry
import gay.`object`.hexdebug.gui.splicing.SplicingTableScreen
import miyucomics.hexcassettes.client.CassetteScreen
import miyucomics.hexcassettes.network.MsgCassetteSyncRequestC2S
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.MenuScreens

/**
 * HexSpoon 的 Fabric 客户端入口：剪接台界面、个人媒质条、磁带界面与同步请求。
 */
object HexSpoonFabricClientInitializer : ClientModInitializer {
    private val PERSONAL_MEDIA_BAR = gay.`object`.hexdebug.HexDebug.id("personal_media_bar")
    private val SPELLBOOK_HINT = HexSpoon.id("spellbook_hint")
    private val SANITY_BAR = HexSpoon.id("sanity_bar")

    override fun onInitializeClient() {
        HexSpoonPacketHandler.initClient()

        MenuScreens.register(HexDebugRegistry.SPLICING_TABLE_MENU) { menu, inv, title ->
            SplicingTableScreen(menu, inv, title)
        }

        HudElementRegistry.addLast(PERSONAL_MEDIA_BAR, HudElement { graphics, _ ->
            gay.`object`.hexdebug.client.PersonalMediaHud.render(graphics)
        })

        KeyMappingHelper.registerKeyMapping(HexSpoonKeybinds.openCassettes)
        KeyMappingHelper.registerKeyMapping(HexSpoonKeybinds.openSpellWheel)
        ClientTickEvents.END_CLIENT_TICK.register {
            val minecraft = Minecraft.getInstance()
            while (HexSpoonKeybinds.openCassettes.consumeClick()) {
                if (minecraft.screen == null) {
                    minecraft.setScreen(CassetteScreen())
                }
            }
            while (HexSpoonKeybinds.openSpellWheel.consumeClick()) {
                SpellWheelClient.tryOpenWheel(minecraft)
            }
        }

        HudElementRegistry.addLast(SPELLBOOK_HINT, HudElement { graphics, _ ->
            SpellbookHintRenderer.render(graphics)
        })
        HudElementRegistry.addLast(SANITY_BAR, HudElement { graphics, _ ->
            dev.hexspoon.client.SanityHud.render(graphics)
        })

        LevelRenderEvents.END_MAIN.register { ctx ->
            dev.hexspoon.client.ClairvoyanceRenderer.render(ctx.poseStack(), ctx.bufferSource())
        }

        SpellWheelClient.init(FabricLoader.getInstance().configDir)
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            // 登录后向服务端请求一次磁带状态（网格间距由原版属性自动同步）
            HexSpoonPacketHandler.sendToServer(MsgCassetteSyncRequestC2S())
        }

        pub.pigeon.yggdyy.hexcreating.client.HexCreatingClientCompat.init()
    }
}
