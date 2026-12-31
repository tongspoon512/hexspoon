package dev.hexspoon.neoforge.client

import dev.drtheo.spellwheel.client.SpellWheelClient
import dev.drtheo.spellwheel.client.SpellbookHintRenderer
import dev.hexspoon.HexSpoon
import dev.hexspoon.neoforge.network.HexSpoonNeoForgePacketHandler
import gay.`object`.hexdebug.HexDebugRegistry
import gay.`object`.hexdebug.client.PersonalMediaHud
import gay.`object`.hexdebug.gui.splicing.SplicingTableScreen
import miyucomics.hexcassettes.client.CassetteClientStorage
import miyucomics.hexcassettes.client.CassetteScreen
import miyucomics.hexcassettes.network.MsgCassetteSyncRequestC2S
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
import net.neoforged.neoforge.common.NeoForge

/**
 * HexSpoon 的 NeoForge 客户端入口。
 */
object HexSpoonNeoForgeClientSetup {
    private val PERSONAL_MEDIA_BAR = gay.`object`.hexdebug.HexDebug.id("personal_media_bar")
    private val SPELLBOOK_HINT = HexSpoon.id("spellbook_hint")
    private val SANITY_BAR = HexSpoon.id("sanity_bar")

    fun register(modBus: IEventBus) {
        modBus.addListener(RegisterKeyMappingsEvent::class.java) { event ->
            event.register(HexSpoonNeoForgeKeybinds.openCassettes)
            event.register(HexSpoonNeoForgeKeybinds.openSpellWheel)
        }

        modBus.addListener(RegisterRenderPipelinesEvent::class.java) { event ->
            event.registerPipeline(dev.hexspoon.client.ClairvoyanceRenderer.PIPELINE)
        }

        modBus.addListener(RegisterMenuScreensEvent::class.java) { event ->
            event.register(HexDebugRegistry.SPLICING_TABLE_MENU) { menu, inv, title ->
                SplicingTableScreen(menu, inv, title)
            }
        }

        modBus.addListener(RegisterGuiLayersEvent::class.java) { event ->
            event.registerAboveAll(PERSONAL_MEDIA_BAR) { graphics, _ ->
                PersonalMediaHud.render(graphics)
            }
            event.registerAboveAll(SPELLBOOK_HINT) { graphics, _ ->
                SpellbookHintRenderer.render(graphics)
            }
            event.registerAboveAll(SANITY_BAR) { graphics, _ ->
                dev.hexspoon.client.SanityHud.render(graphics)
            }
        }

        modBus.addListener(FMLClientSetupEvent::class.java) {
            pub.pigeon.yggdyy.hexcreating.client.HexCreatingClientCompat.init()
            SpellWheelClient.init(FMLPaths.CONFIGDIR.get())
        }

        // 流体贴图与方块实体渲染器是事件驱动的，必须在 mod bus 上单独挂监听；
        // 只放在 FMLClientSetupEvent 里会导致媒质/灵魂液渲染成缺失贴图。
        modBus.addListener(RegisterFluidModelsEvent::class.java) { event ->
            pub.pigeon.yggdyy.hexcreating.client.HexCreatingClientCompat.registerFluidModels(event)
        }
        modBus.addListener(EntityRenderersEvent.RegisterRenderers::class.java) { event ->
            pub.pigeon.yggdyy.hexcreating.client.HexCreatingClientCompat.registerRenderers(event)
        }

        val bus = NeoForge.EVENT_BUS
        bus.addListener(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentParticles::class.java) { event ->
            dev.hexspoon.client.ClairvoyanceRenderer.render(
                event.poseStack,
                Minecraft.getInstance().renderBuffers().bufferSource()
            )
        }
        bus.addListener(ClientTickEvent.Post::class.java) {
            val minecraft = Minecraft.getInstance()
            while (HexSpoonNeoForgeKeybinds.openCassettes.consumeClick()) {
                if (minecraft.screen == null) {
                    minecraft.setScreen(CassetteScreen())
                }
            }
            while (HexSpoonNeoForgeKeybinds.openSpellWheel.consumeClick()) {
                SpellWheelClient.tryOpenWheel(minecraft)
            }
        }
        bus.addListener(ClientPlayerNetworkEvent.LoggingIn::class.java) {
            HexSpoonNeoForgePacketHandler.sendToServer(MsgCassetteSyncRequestC2S())
        }
        // 断开连接/切换服务器时清理客户端卡带缓存与理智 HUD 状态
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut::class.java) {
            CassetteClientStorage.clear()
            dev.hexspoon.client.SanityClientState.reset()
            dev.hexspoon.client.ClairvoyanceClientState.reset()
        }
    }
}
