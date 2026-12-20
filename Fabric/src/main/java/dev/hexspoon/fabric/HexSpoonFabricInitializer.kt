package dev.hexspoon.fabric

import at.petrak.hexcasting.xplat.IXplatAbstractions
import dev.hexspoon.actions.spells.LifeEffectField
import dev.hexspoon.actions.spells.ThreeSunsAdriftField
import at.petrak.hexcasting.common.casting.actions.spells.domain.AreaField
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField
import dev.hexspoon.HexSpoon
import dev.hexspoon.api.HexSpoonActions
import dev.hexspoon.api.HexSpoonIotaTypes
import dev.hexspoon.api.HexSpoonNetworking
import at.petrak.hexcasting.common.lib.hexparse.HexParseCommand
import at.petrak.hexcasting.common.msgs.IMessage
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import dev.hexspoon.fabric.network.HexSpoonPacketHandler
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
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.`object`.builder.v1.entity.FabricDefaultAttributeRegistry
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import ram.talia.moreiotas.fabric.FabricMoreIotasInitializer
import ram.talia.moreiotas.fabric.eventhandlers.ChatEventHandler
import java.util.function.BiConsumer

/**
 * HexSpoon 的 Fabric 服务端入口：注册四个附属内容，并接管它们需要的 tick / 玩家事件。
 */
object HexSpoonFabricInitializer : ModInitializer {
    lateinit var CONFIG: FabricHexSpoonConfig

    override fun onInitialize() {
        CONFIG = FabricHexSpoonConfig.setup()
        HexSpoonPacketHandler.init()
        HexSpoonNetworking.setPlatform(object : HexSpoonNetworking.Platform {
            override fun sendToPlayer(player: net.minecraft.server.level.ServerPlayer, message: IMessage) =
                HexSpoonPacketHandler.sendToPlayer(player, message)

            override fun sendToServer(message: IMessage) =
                HexSpoonPacketHandler.sendToServer(message)
        })

        initListeners()
        initRegistries()

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            HexParseCommand.register(dispatcher)
        }
    }

    private fun initListeners() {
        ServerTickEvents.START_SERVER_TICK.register(OpScheduleCall::ProcessQueue)
        ServerTickEvents.END_LEVEL_TICK.register(ThreeSunsAdriftField::tick)
        ServerTickEvents.END_LEVEL_TICK.register(LifeEffectField::tick)
        ServerTickEvents.END_LEVEL_TICK.register(AreaField::tick)
        ServerTickEvents.END_LEVEL_TICK.register(InfinityVoidField::tick)
        ServerLifecycleEvents.SERVER_STOPPING.register { ThreeSunsAdriftField.clear() }
        ServerLifecycleEvents.SERVER_STOPPING.register { LifeEffectField.clear() }
        ServerLifecycleEvents.SERVER_STOPPING.register { AreaField.clear() }
        ServerLifecycleEvents.SERVER_STOPPING.register { InfinityVoidField.clear() }
        ServerLivingEntityEvents.AFTER_DEATH.register { entity, source ->
            if (entity is ServerPlayer) {
                // 死亡时强制结束所有卡带队列（保留已购买槽位）
                entity.cassetteState.hexes.clear()
                AreaField.onOwnerDeath(entity)
                InfinityVoidField.onPlayerDeath(entity)
                // 新宿决战：用领域重叠抹除过对方领域后将其击杀
                val killer = source.entity as? ServerPlayer
                if (killer != null && AreaField.consumeGrudge(entity.uuid, killer.uuid)) {
                    val holder = entity.level().server?.advancements?.get(HexSpoon.id("shinjuku_showdown"))
                    if (holder != null) {
                        killer.advancements.award(holder, "grant")
                    }
                }
            }
        }
        ServerLifecycleEvents.SERVER_STARTING.register(OpScheduleCall::ResetQueue)
        ServerTickEvents.END_LEVEL_TICK.register { level -> PersonalMediaRegen.tick(level) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            PersonalManaHolder.forget(handler.player)
            OpScheduleCall.forgetPlayer(handler.player)
            ChatEventHandler.forgetPlayer(handler.player)
        }
        ServerLifecycleEvents.SERVER_STARTING.register { ChatEventHandler.clear() }
        ServerLifecycleEvents.SERVER_STOPPING.register { ChatEventHandler.clear() }
        ServerLifecycleEvents.SERVER_STARTED.register { PersonalManaHolder.clearCaches() }
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { _, _, _ ->
            PersonalManaHolder.clearCaches()
            ChatEventHandler.clear()
        }

        // hexcassettes: 每 tick 推进所有玩家的卡带队列；死亡后清空队列但保留槽位
        ServerTickEvents.END_SERVER_TICK.register { server ->
            for (player in server.playerList.players) {
                if (player.isDeadOrDying) continue
                player.cassetteState.tick(player)
            }
        }
        ServerPlayerEvents.AFTER_RESPAWN.register { oldPlayer, newPlayer, alive ->
            // 非死亡重生（如末地返回）保留队列；死亡重生清空队列，只保留已购买槽位
            newPlayer.cassetteState.copyFrom(oldPlayer.cassetteState, alive)
            newPlayer.cassetteState.sync(newPlayer)
        }

        CreativeModeTabEvents.MODIFY_OUTPUT_ALL.register { tab, output ->
            if (tab == at.petrak.hexcasting.common.lib.HexCreativeTabs.HEX) {
                output.accept(HexSpoonItems.LENS_ASSEMBLY)
                output.accept(HexSpoonItems.SLOW_RELEASE_SAW)
                output.accept(HexDebugRegistry.SPLICING_TABLE_ITEM)
                output.accept(HexCassetteItems.CASSETTE)
                if (pub.pigeon.yggdyy.hexcreating.HexCreatingCompat.isCreateLoaded()) {
                    pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.addCreativeTab(output)
                }
            }
        }
    }

    private fun initRegistries() {
        HexSpoonItems.registerItems(bind(BuiltInRegistries.ITEM))
        HexSpoonActions.register(bind(IXplatAbstractions.INSTANCE.actionRegistry))
        HexSpoonIotaTypes.registerTypes(bind(IXplatAbstractions.INSTANCE.iotaTypeRegistry))

        HexCassetteSounds.registerSounds(bind(BuiltInRegistries.SOUND_EVENT))
        HexCassetteItems.registerItems(bind(BuiltInRegistries.ITEM))

        // HexCreating 是软集成：未安装 Create 时不触碰任何相关注册。
        if (pub.pigeon.yggdyy.hexcreating.HexCreatingCompat.isCreateLoaded()) {
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerFluids(bind(BuiltInRegistries.FLUID))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerBlocks(bind(BuiltInRegistries.BLOCK))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerBlockItems(bind(BuiltInRegistries.ITEM))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerItems(bind(BuiltInRegistries.ITEM))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerBlockEntities(bind(BuiltInRegistries.BLOCK_ENTITY_TYPE))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerActions(bind(IXplatAbstractions.INSTANCE.actionRegistry))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.registerIotaTypes(bind(IXplatAbstractions.INSTANCE.iotaTypeRegistry))
            pub.pigeon.yggdyy.hexcreating.HexCreatingRegistration.init()
        }

        HexDebugRegistry.registerBlocks(bind(BuiltInRegistries.BLOCK))
        HexDebugRegistry.registerBlockItems(bind(BuiltInRegistries.ITEM))
        HexDebugRegistry.registerBlockEntities(bind(BuiltInRegistries.BLOCK_ENTITY_TYPE))
        HexDebugRegistry.registerMenus(bind(BuiltInRegistries.MENU))

        HexDebugAttributes.register(bind(BuiltInRegistries.ATTRIBUTE))
        // 26.1 可能在 mod 初始化前就烘焙了玩家默认属性，注册完新属性后需要重建供应商。
        // 必须把 HexDebug 的三个属性显式加回去，否则 Player 的供应商里没有它们，
        // 首次读取 personal_media_regen 时会抛 IllegalArgumentException。
        FabricDefaultAttributeRegistry.register(
            EntityType.PLAYER,
            Player.createAttributes()
                .add(HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA))
                .add(HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA_MAX))
                .add(HexDebugAttributes.holder(HexDebugAttributes.PERSONAL_MEDIA_REGEN))
        )

        HexDebugActions.register(bind(IXplatAbstractions.INSTANCE.actionRegistry))
        HexCassetteActions.register(bind(IXplatAbstractions.INSTANCE.actionRegistry))
        CassetteTrigger.register()

        // MoreIotas
        FabricMoreIotasInitializer.init()
        FabricMoreIotasInitializer.initRegistries()
    }

    private fun <T : Any> bind(registry: Registry<T>): BiConsumer<T, Identifier> =
        BiConsumer<T, Identifier> { t, id -> Registry.register(registry, id, t) }
}
