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
        dev.hexspoon.grid.GridSpacingStore.setPlatform(object : dev.hexspoon.grid.GridSpacingStore.Platform {
            override fun getSpacing(player: net.minecraft.server.level.ServerPlayer): Double =
                player.getData(HexSpoonAttachments.GRID_SPACING).spacing

            override fun setSpacing(player: net.minecraft.server.level.ServerPlayer, spacing: Double) {
                player.getData(HexSpoonAttachments.GRID_SPACING).spacing = spacing
            }
        })
        dev.hexspoon.sanity.SanityStore.setPlatform(object : dev.hexspoon.sanity.SanityStore.Platform {
            override fun getSanity(player: net.minecraft.server.level.ServerPlayer): Double =
                player.getData(HexSpoonAttachments.SANITY).sanity

            override fun setSanity(player: net.minecraft.server.level.ServerPlayer, sanity: Double) {
                player.getData(HexSpoonAttachments.SANITY).sanity = sanity
            }

            override fun isInitialized(player: net.minecraft.server.level.ServerPlayer): Boolean =
                player.getData(HexSpoonAttachments.SANITY).initialized

            override fun setInitialized(player: net.minecraft.server.level.ServerPlayer, initialized: Boolean) {
                player.getData(HexSpoonAttachments.SANITY).initialized = initialized
            }

            override fun isMigrated(player: net.minecraft.server.level.ServerPlayer): Boolean =
                player.getData(HexSpoonAttachments.SANITY).migrated

            override fun setMigrated(player: net.minecraft.server.level.ServerPlayer, migrated: Boolean) {
                player.getData(HexSpoonAttachments.SANITY).migrated = migrated
            }

            override fun getLockEnd(player: net.minecraft.server.level.ServerPlayer): Long =
                player.getData(HexSpoonAttachments.SANITY).lockEndGameTime

            override fun setLockEnd(player: net.minecraft.server.level.ServerPlayer, lockEndGameTime: Long) {
                player.getData(HexSpoonAttachments.SANITY).lockEndGameTime = lockEndGameTime
            }
        })

        dev.hexspoon.logistics.LogisticsBindingStore.setPlatform(
            object : dev.hexspoon.logistics.LogisticsBindingStore.Platform {
                override fun get(player: net.minecraft.server.level.ServerPlayer): dev.hexspoon.logistics.LogisticsBindingStore.Binding {
                    val data = player.getData(HexSpoonAttachments.LOGISTICS_BINDING)
                    val id = if (data.networkId.isEmpty()) null else runCatching { java.util.UUID.fromString(data.networkId) }.getOrNull()
                    return dev.hexspoon.logistics.LogisticsBindingStore.Binding(id, data.lastAddress)
                }

                override fun set(player: net.minecraft.server.level.ServerPlayer, binding: dev.hexspoon.logistics.LogisticsBindingStore.Binding) {
                    val data = player.getData(HexSpoonAttachments.LOGISTICS_BINDING)
                    data.networkId = binding.networkId()?.toString() ?: ""
                    data.lastAddress = binding.lastAddress()
                }
            }
        )

        modBus.addListener(RegisterEvent::class.java, ::onRegister)
        modBus.addListener(FMLCommonSetupEvent::class.java) { commonSetup() }
        modBus.addListener(EntityAttributeModificationEvent::class.java, ::onAttributeModification)
        modBus.addListener(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent::class.java) { event ->
            if (HexCreatingCompat.isCreateLoaded()) {
                event.put(
                    pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossEntities.OVERTHINKING,
                    pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBoss.createAttributes().build()
                )
            }
        }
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
        ) { event ->
            HexParseCommand.register(event.dispatcher)
            dev.hexspoon.sanity.SanityCommand.register(event.dispatcher)
        }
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
                dev.hexspoon.items.HexSpoonCommonItems.registerItems(bind(event, Registries.ITEM))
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
            Registries.ENTITY_TYPE -> {
                event.register(Registries.ENTITY_TYPE, HexSpoon.id("sanity_nightmare")) {
                    dev.hexspoon.api.HexSpoonEntities.NIGHTMARE
                }
                if (HexCreatingCompat.isCreateLoaded()) {
                    HexCreatingRegistration.registerEntityTypes(bind(event, Registries.ENTITY_TYPE))
                }
            }
            Registries.ATTRIBUTE -> {
                HexDebugAttributes.register(bind(event, Registries.ATTRIBUTE))
                dev.hexspoon.attributes.HexSpoonAttributes.register(bind(event, Registries.ATTRIBUTE))
            }
            NeoForgeRegistries.Keys.ATTACHMENT_TYPES -> {
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("cassettes")) {
                    HexSpoonAttachments.CASSETTES
                }
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("chat_prefix")) {
                    HexSpoonAttachments.CHAT_PREFIX
                }
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("grid_spacing")) {
                    HexSpoonAttachments.GRID_SPACING
                }
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("sanity")) {
                    HexSpoonAttachments.SANITY
                }
                event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HexSpoon.id("logistics_binding")) {
                    HexSpoonAttachments.LOGISTICS_BINDING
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
            dev.hexspoon.attributes.HexSpoonAttributes.holder(dev.hexspoon.attributes.HexSpoonAttributes.SANITY),
            dev.hexspoon.attributes.HexSpoonAttributes.holder(dev.hexspoon.attributes.HexSpoonAttributes.SANITY_MAX),
            dev.hexspoon.attributes.HexSpoonAttributes.holder(dev.hexspoon.attributes.HexSpoonAttributes.GRID_SPACING),
        )) {
            event.add(EntityType.PLAYER, holder)
        }
    }

    private fun onBuildCreativeTab(event: BuildCreativeModeTabContentsEvent) {
        if (event.tab == at.petrak.hexcasting.common.lib.HexCreativeTabs.HEX) {
            event.accept(HexSpoonItems.LENS_ASSEMBLY)
            event.accept(HexSpoonItems.SLOW_RELEASE_SAW)
            event.accept(HexSpoonItems.SOUL_ELIXIR)
            event.accept(HexSpoonItems.CALMING_POTION)
            event.accept(dev.hexspoon.items.HexSpoonCommonItems.DELIRIUM_RESIDUE)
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

        bus.addListener(ServerStartingEvent::class.java) { event ->
            OpScheduleCall.ResetQueue(event.server)
            dev.hexspoon.sanity.SanityManager.clearAll()
            dev.hexspoon.curse.CurseStrikeManager.clear()
            dev.hexspoon.logistics.LogisticsSessions.clearAll()
        }
        bus.addListener(ServerStoppingEvent::class.java) {
            PersonalManaHolder.clearCaches()
            dev.hexspoon.sanity.SanityManager.clearAll()
            dev.hexspoon.curse.CurseStrikeManager.clear()
            dev.hexspoon.logistics.LogisticsSessions.clearAll()
        }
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
            dev.hexspoon.curse.CurseStrikeManager.tickEnd(event.server)
        }
        bus.addListener(LevelTickEvent.Post::class.java) { event ->
            val level = event.level as? net.minecraft.server.level.ServerLevel ?: return@addListener
            ThreeSunsAdriftField.tick(level)
            LifeEffectField.tick(level)
            AreaField.tick(level)
            InfinityVoidField.tick(level)
            PersonalMediaRegen.tick(level)
            dev.hexspoon.sanity.SanityManager.tick(level)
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
        bus.addListener(PlayerEvent.PlayerLoggedInEvent::class.java) { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            dev.hexspoon.grid.GridSpacingStore.migrateLegacy(player)
            dev.hexspoon.sanity.SanityManager.onPlayerJoin(player)
        }
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent::class.java) { event ->
            val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
            PersonalManaHolder.forget(player)
            OpScheduleCall.forgetPlayer(player)
            NeoForgeMoreIotasXplat.forgetPlayer(player)
            dev.hexspoon.sanity.SanityManager.onPlayerLeave(player)
            dev.hexspoon.logistics.LogisticsSessions.remove(player)
        }
        bus.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem::class.java) { event ->
            if (event.side.isServer) {
                val player = event.entity as? net.minecraft.server.level.ServerPlayer ?: return@addListener
                if (dev.hexspoon.sanity.SanityManager.tryCrystalCalm(player, event.itemStack)) {
                    event.cancellationResult = net.minecraft.world.InteractionResult.SUCCESS
                    event.isCanceled = true
                }
            }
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
