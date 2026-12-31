package pub.pigeon.yggdyy.hexcreating.cast

import com.simibubi.create.Create
import com.simibubi.create.content.logistics.BigItemStack
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts
import dev.hexspoon.api.HexSpoonNetworking
import dev.hexspoon.logistics.LogisticsBindingStore
import dev.hexspoon.logistics.LogisticsBridge
import dev.hexspoon.logistics.LogisticsSessions
import dev.hexspoon.logistics.StockEntry
import dev.hexspoon.network.MsgLogisticsOpenS2C
import dev.hexspoon.network.MsgLogisticsStockS2C
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import java.util.UUID

/**
 * Fabric（Create-Fly）端的物流网络桥接：直接调用 Create 的静态网络级 API，不依赖库存终端方块。
 */
object LogisticsCompat : LogisticsBridge.Platform {
    private const val MAX_LINES = 27
    private const val MAX_TOTAL_ITEMS = 10000
    private const val MAX_ADDRESS_LENGTH = 64

    fun register() {
        LogisticsBridge.setPlatform(this)
    }

    /** 读取某个方块所属的 Create 物流网络 UUID；非物流链接方块返回 null。 */
    fun getNetworkId(level: Level, pos: BlockPos): UUID? {
        val be = level.getBlockEntity(pos) as? SmartBlockEntity ?: return null
        val behaviour = be.getBehaviour(LogisticallyLinkedBehaviour.TYPE) ?: return null
        return behaviour.freqId
    }

    fun mayInteract(networkId: UUID, player: ServerPlayer): Boolean =
        Create.LOGISTICS.mayInteract(networkId, player)

    private fun summaryEntries(networkId: UUID): Pair<List<StockEntry>, Int> {
        val summary = LogisticsManager.getSummaryOfNetwork(networkId, true)
        val entries = ArrayList<StockEntry>(summary.stacks.size)
        for (big in summary.stacks) {
            if (big.stack.isEmpty || big.count <= 0) continue
            entries.add(StockEntry(big.stack.copyWithCount(1), big.count))
        }
        entries.sortWith(compareByDescending<StockEntry> { it.count() }.thenBy { it.stack().hoverName.string })
        return entries to summary.contributingLinks
    }

    private fun sendOpen(player: ServerPlayer, networkId: UUID, entries: List<StockEntry>, links: Int) {
        val address = LogisticsBindingStore.get(player).lastAddress()
        HexSpoonNetworking.sendToPlayer(player, MsgLogisticsOpenS2C.of(player, networkId, address, links, entries))
    }

    private fun sendStock(player: ServerPlayer, networkId: UUID, entries: List<StockEntry>, links: Int) {
        HexSpoonNetworking.sendToPlayer(player, MsgLogisticsStockS2C.of(player, networkId, links, entries))
    }

    override fun open(player: ServerPlayer, networkId: UUID) {
        if (LogisticsBindingStore.get(player).networkId() != networkId) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.not_tuned"))
            return
        }
        if (!mayInteract(networkId, player)) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.locked"))
            return
        }
        val (entries, links) = summaryEntries(networkId)
        LogisticsSessions.put(player, LogisticsSessions.Session(networkId, entries, links))
        sendOpen(player, networkId, entries, links)
    }

    override fun refresh(player: ServerPlayer, networkId: UUID) {
        if (LogisticsBindingStore.get(player).networkId() != networkId) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.not_tuned"))
            return
        }
        if (!mayInteract(networkId, player)) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.locked"))
            return
        }
        val (entries, links) = summaryEntries(networkId)
        LogisticsSessions.put(player, LogisticsSessions.Session(networkId, entries, links))
        sendStock(player, networkId, entries, links)
    }

    override fun order(player: ServerPlayer, networkId: UUID, lines: List<LogisticsBridge.OrderLine>, address: String) {
        if (LogisticsBindingStore.get(player).networkId() != networkId) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.not_tuned"))
            return
        }
        if (!mayInteract(networkId, player)) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.locked"))
            return
        }
        val trimmed = address.trim().take(MAX_ADDRESS_LENGTH)
        if (trimmed.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.address_required"))
            return
        }
        val session = LogisticsSessions.get(player)
        if (session == null || session.networkId() != networkId) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.session_expired"))
            return
        }
        val snapshot = session.entries()
        val (availableEntries, links) = summaryEntries(networkId)
        val orderStacks = ArrayList<BigItemStack>()
        var total = 0
        for (line in lines.take(MAX_LINES)) {
            if (line.count() <= 0) continue
            val wanted = snapshot.getOrNull(line.index()) ?: continue
            val available = availableEntries.firstOrNull {
                ItemStack.isSameItemSameComponents(it.stack(), wanted.stack())
            } ?: continue
            val remainingCap = (MAX_TOTAL_ITEMS - total).coerceAtLeast(0)
            if (remainingCap <= 0) break
            val count = line.count().coerceAtMost(available.count()).coerceAtMost(remainingCap)
            if (count <= 0) continue
            orderStacks.add(BigItemStack(available.stack().copyWithCount(1), count))
            total += count
        }
        if (orderStacks.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.nothing_to_send"))
            return
        }
        val success = try {
            LogisticsManager.broadcastPackageRequest(
                networkId,
                LogisticallyLinkedBehaviour.RequestType.PLAYER,
                PackageOrderWithCrafts.simple(orderStacks),
                null,
                trimmed,
            )
        } catch (e: Exception) {
            false
        }
        if (!success) {
            player.sendOverlayMessage(Component.translatable("hexcreating.message.order_failed"))
            return
        }
        LogisticsBindingStore.setLastAddress(player, trimmed)
        player.sendOverlayMessage(Component.translatable("hexcreating.message.order_sent", total, trimmed))
        val (newEntries, newLinks) = summaryEntries(networkId)
        LogisticsSessions.put(player, LogisticsSessions.Session(networkId, newEntries, newLinks))
        sendStock(player, networkId, newEntries, newLinks)
    }
}
