package dev.hexspoon.neoforge

import dev.hexspoon.actions.spells.LifeEffectField
import dev.hexspoon.actions.spells.ThreeSunsAdriftField
import at.petrak.hexcasting.common.casting.actions.spells.domain.AreaField
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField
import at.petrak.hexcasting.common.lib.HexRegistries
import dev.hexspoon.HexSpoon
import dev.hexspoon.api.HexSpoonActions
import dev.hexspoon.api.HexSpoonIotaTypes
import dev.hexspoon.api.HexSpoonNetworking
import at.petrak.hexcasting.common.lib.hexparse.HexParseCommand
import at.petrak.hexcasting.common.msgs.IMessage
import dev.hexspoon.neoforge.attachment.HexSpoonAttachments
import dev.hexspoon.neoforge.network.HexSpoonNeoForgePacketHandler
import gay.`object`.hexdebug.HexDebugRegistry
import gay.`object`.hexdebug.actions.HexDebugActions
import gay.`object`.hexdebug.actions.OpScheduleCall
import gay.`object`.hexdebug.media.HexDebugAttributes
import gay.`object`.hexdebug.media.PersonalManaHolder
import gay.`object`.hexdebug.media.PersonalMediaRegen
import miyucomics.hexcassettes.HexCassetteItems
import miyucomics.hexcassettes.HexCassetteSounds
import miyucomics.hexcassettes.actions.HexCassetteActions
import miyucomics.hexcassettes.advancements.CassetteTrigger
import miyucomics.hexcassettes.cassetteState
import pub.pigeon.yggdyy.hexcreating.HexCreatingCompat
import pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent
import net.neoforged.neoforge.event.OnDatapackSyncEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStartingEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import net.neoforged.neoforge.registries.NeoForgeRegistries
import net.neoforged.neoforge.registries.RegisterEvent
import ram.talia.moreiotas.common.lib.hex.MoreIotasActions
import ram.talia.moreiotas.common.lib.hex.MoreIotasArithmetics
import ram.talia.moreiotas.common.lib.hex.MoreIotasIotaTypes
import ram.talia.moreiotas.neoforge.NeoForgeMoreIotasXplat
import java.util.function.BiConsumer

/**
 * HexSpoon 的 NeoForge 入口：注册四个附属内容，并接管它们需要的注册表与事件。
 */
@Mod(HexSpoon.MOD_ID)
class HexSpoonNeoForgeInitializer(modBus: IEventBus, modContainer: ModContainer) {
    init {
        CONFIG = NeoForgeHexSpoonConfig.setup()

        HexSpoonNeoForgePacketHandler.init(modBus)
        HexSpoonNetworking.setPlatform(object : HexSpoonNetworking.Platform {
            override fun sendToPlayer(player: net.minecraft.server.level.ServerPlayer, message: IMessage) =
                HexSpoonNeoForgePacketHandler.sendToPlayer(player, message)

            override fun sendToServer(message: IMessage) =
                HexSpoonNeoForgePacketHandler.sendToServer(message)
        })

        modBus.addListener(RegisterEvent::class.java, ::onRegister)
        modBus.addListener(FMLCommonSetupEvent::class.java) { commonSetup() }
        modBus.addListener(EntityAttributeModificationEvent::class.java, ::onAttributeModification)
        modBus.addListener(BuildCreativeModeTabContentsEvent::class.java, ::onBuildCreativeTab)
        modBus.addListener(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent::class.java) { event ->
            if (HexCreatingCompat.isCreateLoaded()) {
                pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlockEntities.registerCapabilities(event)
            }
        }

        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient) {
            dev.hexspoon.neoforge.client.HexSpoonNeoForgeClientSetup.register(modBus)
            modContainer.registerExtensionPoint(
                net.neoforged.neoforge.client.gui.IConfigScreenFactory::class.java,
                net.neoforged.neoforge.client.gui.IConfigScreenFactory { _, parent ->
                    dev.hexspoon.client.gui.HexSpoonConfigScreen(
                        parent,
                        {
                            me.shedaniel.autoconfig.AutoConfigClient.getConfigScreen(
                                NeoForgeHexSpoonConfig::class.java, parent
                            ).get()
                        },
                        { dev.drtheo.spellwheel.client.config.WheelConfigScreen.create(parent) }
                    )
                }
            )
        }

        registerGameEvents()

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            net.neoforged.neoforge.event.RegisterCommandsEvent::class.java
        ) { event -> HexParseCommand.register(event.dispatcher) }
    }

    private fun onRegister(event: RegisterEvent) {
        when (event.registryKey) {
            Registries.SOUND_EVENT ->
                HexCassetteSounds.registerSounds(bind(event, Registries.SOUND_EVENT))
            Registries.BLOCK -> {
                HexDebugRegistry.registerBlocks(bind(event, Registries.BLOCK))
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerBlocks(bind(event, Registries.BLOCK))
                }
            }
            Registries.ITEM -> {
                HexSpoonItems.registerItems(bind(event, Registries.ITEM))
                HexCassetteItems.registerItems(bind(event, Registries.ITEM))
                HexDebugRegistry.registerBlockItems(bind(event, Registries.ITEM))
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerBlockItems(bind(event, Registries.ITEM))
                    HexCreatingRegistration.registerItems(bind(event, Registries.ITEM))
                }
            }
            Registries.FLUID -> {
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerFluids(bind(event, Registries.FLUID))
                }
            }
            NeoForgeRegistries.Keys.FLUID_TYPES -> {
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerFluidTypes(bind(event, NeoForgeRegistries.Keys.FLUID_TYPES))
                }
            }
            Registries.BLOCK_ENTITY_TYPE -> {
                HexDebugRegistry.registerBlockEntities(bind(event, Registries.BLOCK_ENTITY_TYPE))
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerBlockEntities(bind(event, Registries.BLOCK_ENTITY_TYPE))
                }
            }
            Registries.MENU -> HexDebugRegistry.registerMenus(bind(event, Registries.MENU))
            Registries.ATTRIBUTE -> HexDebugAttributes.register(bind(event, Registries.ATTRIBUTE))
            NeoForgeRegistries.Keys.ATTACHMENT_TYPES -> {
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("cassettes")) {
                    HexSpoonAttachments.CASSETTES
                }
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("chat_prefix")) {
                    HexSpoonAttachments.CHAT_PREFIX
                }
            }
            BuiltInRegistries.TRIGGER_TYPES.key() -> CassetteTrigger.register()
            HexRegistries.ACTION -> {
                HexSpoonActions.register(bind(event, HexRegistries.ACTION))
                HexDebugActions.register(bind(event, HexRegistries.ACTION))
                MoreIotasActions.register(bind(event, HexRegistries.ACTION))
                HexCassetteActions.register(bind(event, HexRegistries.ACTION))
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerActions(bind(event, HexRegistries.ACTION))
                }
            }
            HexRegistries.IOTA_TYPE -> {
                HexSpoonIotaTypes.registerTypes(bind(event, HexRegistries.IOTA_TYPE))
                MoreIotasIotaTypes.registerTypes(bind(event, HexRegistries.IOTA_TYPE))
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerIotaTypes(bind(event, HexRegistries.IOTA_TYPE))
                }
            }
            HexRegistries.ARITHMETIC -> MoreIotasArithmetics.register(bind(event, HexRegistries.ARITHMETIC))
            else -> if (HexCreatingCompat.isCreateLoaded() &&
                event.registryKey.identifier() == Identifier.fromNamespaceAndPath("create", "display_source")) {
                pub.pigeon.yggdyy.hexcreating.create.HexCreatingDisplaySources.registerDisplaySources(event)
            }
        }
    }

    private fun commonSetup() {
        HexCreatingCompat.init()
        ram.talia.moreiotas.xplat.IXplatAbstractions.INSTANCE = NeoForgeMoreIotasXplat
    }

    private fun onAttributeModification(event: EntityAttributeModificationEvent) {
        for (holder in listOf(
            HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA),
            HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA_MAX),
            HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA_REGEN),
        )) {
            event.add(EntityType.PLAYER, holder)
        }
    }

    private fun onBuildCreativeTab(event: BuildCreativeModeTabContentsEvent) {
        if (event.tab == at.petrak.hexcasting.common.lib.HexCreativeTabs.HEX) {
            event.accept(HexSpoonItems.LENS_ASSEMBLY)
            event.accept(HexSpoonItems.SLOW_RELEASE_SAW)
            event.accept(HexDebugRegistry.SPLICING_TABLE_ITEM)
            event.accept(HexCassetteItems.CASSETTE)
            if (HexCreatingCompat.isCreateLoaded()) {
                HexCreatingRegistration.addCreativeTab(object : net.minecraft.world.item.CreativeModeTab.Output {
                    override fun accept(
                        stack: net.minecraft.world.item.ItemStack,
                        visibility: net.minecraft.world.item.CreativeModeTab.TabVisibility
                    ) {
                        event.accept(stack, visibility)
                    }
                })
            }
        }
    }

    private fun registerGameEvents() {
        val bus = NeoForge.EVENT_BUS

        bus.addListener(ServerStartingEvent::class.java) { event -> OpScheduleCall.ResetQueue(event.server) }
        bus.addListener(ServerStoppingEvent::class.java) { PersonalManaHolder.clearCaches() }
        // 与 Fabric 一致：启动完成与数据包重载（NeoForge 在 /reload 后以 player=null 触发 OnDatapackSyncEvent）时清理缓存
        bus.addListener(ServerStartedEvent::class.java) { PersonalManaHolder.clearCaches() }
        bus.addListener(OnDatapackSyncEvent::class.java) { event ->
            if (event.player == null) {
                PersonalManaHolder.clearCaches()
            }
        }
        bus.addListener(ServerTickEvent.Pre::class.java) { event -> OpScheduleCall.ProcessQueue(event.server) }
        bus.addListener(ServerTickEvent.Post::class.java) { event ->
            for (player in event.server.playerList.players) {
                // 死亡等待重生期间不推进/施放卡带队列
                if (player.isDeadOrDying) continue
                player.cassetteState.tick(player)
            }
        }
        bus.addListener(LevelTickEvent.Post::class.java) { event ->
            val level = event.level as? net.minecraft.server.level.ServerLevel ?: return@addListener
            ThreeSunsAdriftField.tick(level)
            LifeEffectField.tick(level)
            AreaField.tick(level)
            InfinityVoidField.tick(level)
            PersonalMediaRegen.tick(level)
        }
        bus.addListener(ServerStoppingEvent::class.java) {
            ThreeSunsAdriftField.clear()
            LifeEffectField.clear()
            AreaField.clear()
            InfinityVoidField.clear()
        }
        bus.addListener(LivingDeathEvent::class.java) { event ->
            val entity = event.entity
            if (entity is net.minecraft.server.level.ServerPlayer) {
                AreaField.onOwnerDeath(entity)
                InfinityVoidField.onPlayerDeath(entity)
                val killer = event.source.entity as? net.minecraft.server.level.ServerPlayer
                if (killer != null && AreaField.consumeGrudge(entity.uuid, killer.uuid)) {
                    val holder = entity.level().server?.advancements?.get(HexSpoon.id("shinjuku_showdown"))
                    if (holder != null) {
                        killer.advancements.award(holder, "grant")
                    }
                }
            }
        }
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent::class.java) { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            PersonalManaHolder.forget(player)
            OpScheduleCall.forgetPlayer(player)
            NeoForgeMoreIotasXplat.forgetPlayer(player)
        }
        // 停服/重载时清理聊天缓存，避免跨存档残留
        bus.addListener(ServerStoppingEvent::class.java) { NeoForgeMoreIotasXplat.clear() }
        bus.addListener(ServerStartingEvent::class.java) { NeoForgeMoreIotasXplat.clear() }
        bus.addListener(PlayerEvent.Clone::class.java) { event ->
            val oldPlayer = event.original as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            val newPlayer = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            // 非死亡重生（如末地返回）保留队列；死亡重生清空队列，只保留已购买槽位
            newPlayer.cassetteState.copyFrom(oldPlayer.cassetteState, !event.isWasDeath)
            newPlayer.cassetteState.sync(newPlayer)
        }
        // 死亡时强制结束所有卡带队列（保留已购买槽位）
        bus.addListener(LivingDeathEvent::class.java) { event ->
            val entity = event.entity
            if (entity is net.minecraft.server.level.ServerPlayer) {
                entity.cassetteState.hexes.clear()
            }
        }
        bus.addListener(LivingDeathEvent::class.java) { event ->
            val entity = event.entity
            if (entity is net.minecraft.server.level.ServerPlayer) {
                PersonalManaHolder.forget(entity)
            }
        }
        bus.addListener(net.neoforged.neoforge.event.ServerChatEvent::class.java) { event ->
            NeoForgeMoreIotasXplat.receiveChat(event)
        }
    }

    private fun <T : Any> bind(event: RegisterEvent, key: ResourceKey<out Registry<T>>): BiConsumer<T, Identifier> =
        BiConsumer { value, id -> event.register(key, id) { value } }

    companion object {
        lateinit var CONFIG: NeoForgeHexSpoonConfig
            private set
    }
}
