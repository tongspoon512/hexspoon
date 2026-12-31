package dev.hexspoon.client.gui

import dev.hexspoon.api.HexSpoonNetworking
import dev.hexspoon.logistics.LogisticsBridge
import dev.hexspoon.logistics.StockEntry
import dev.hexspoon.network.MsgLogisticsOrderC2S
import dev.hexspoon.network.MsgLogisticsRefreshC2S
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * 自建「发报机」界面：展示绑定物流网络的库存，可搜索、加入发报单并填写收件地址发报。
 * 不引用任何 Create 客户端类，Fabric / NeoForge 共用。
 */
class LogisticsDispatchScreen(
    private val networkId: UUID,
    initialAddress: String,
    private var contributingLinks: Int,
    private var entries: List<StockEntry>,
) : Screen(Component.translatable("gui.hexspoon.logistics.title")) {

    private var addressText: String = initialAddress
    private var searchText: String = ""
    private var filtered: List<IndexedValue<StockEntry>> = entries.withIndex().toList()
    private val cart = LinkedHashMap<Int, Int>()
    private var scrollRow = 0
    private var status: Component? = null

    private lateinit var searchBox: EditBox
    private lateinit var addressBox: EditBox

    private var ox = 0
    private var oy = 0

    private val searchX get() = ox + 12
    private val searchY get() = oy + 24
    private val gridX get() = ox + 12
    private val gridY get() = oy + 46
    private val gridW get() = GRID_COLS * CELL
    private val gridH get() = GRID_ROWS * CELL
    private val cartX get() = ox + 186
    private val cartY get() = oy + 24
    private val cartListY get() = oy + 42
    private val addressX get() = ox + 12
    private val addressY get() = oy + 216
    private val sendX get() = ox + 320
    private val refreshX get() = ox + 376

    override fun init() {
        super.init()
        ox = (width - PANEL_W) / 2
        oy = (height - PANEL_H) / 2

        searchBox = EditBox(font, searchX, searchY, gridW, 16, Component.translatable("gui.hexspoon.logistics.search"))
        searchBox.setMaxLength(32)
        searchBox.setHint(Component.translatable("gui.hexspoon.logistics.search_hint"))
        searchBox.setValue(searchText)
        searchBox.setResponder {
            searchText = it
            rebuildFiltered()
        }
        addRenderableWidget(searchBox)

        addressBox = EditBox(font, addressX, addressY, 300, 16, Component.translatable("gui.hexspoon.logistics.address"))
        addressBox.setMaxLength(64)
        addressBox.setHint(Component.translatable("gui.hexspoon.logistics.address_hint"))
        addressBox.setValue(addressText)
        addressBox.setResponder { addressText = it }
        addRenderableWidget(addressBox)

        rebuildFiltered()
    }

    // ---------------------------------------------------------------- state

    private fun maxScrollRow(): Int {
        val rows = (filtered.size + GRID_COLS - 1) / GRID_COLS
        return max(0, rows - GRID_ROWS)
    }

    private fun rebuildFiltered() {
        val query = searchText.trim().lowercase()
        filtered = if (query.isEmpty()) {
            entries.withIndex().toList()
        } else {
            entries.withIndex().filter { (_, entry) ->
                entry.stack().hoverName.string.lowercase().contains(query)
            }
        }
        scrollRow = scrollRow.coerceIn(0, maxScrollRow())
    }

    fun applyStock(newNetworkId: UUID, newContributingLinks: Int, newEntries: List<StockEntry>) {
        if (newNetworkId != networkId) return
        val oldCart = cart.entries.mapNotNull { (index, count) ->
            entries.getOrNull(index)?.let { it.stack() to count }
        }
        entries = newEntries
        contributingLinks = newContributingLinks
        cart.clear()
        for ((oldStack, count) in oldCart) {
            val newIndex = entries.indexOfFirst { ItemStack.isSameItemSameComponents(it.stack(), oldStack) }
            if (newIndex >= 0) {
                cart[newIndex] = count.coerceIn(1, entries[newIndex].count())
            }
        }
        rebuildFiltered()
        status = Component.translatable("gui.hexspoon.logistics.refreshed")
    }

    private fun addToCart(entryIndex: Int, amount: Int) {
        val entry = entries.getOrNull(entryIndex) ?: return
        if (entry.count() <= 0) return
        val old = cart[entryIndex] ?: 0
        if (old == 0 && cart.size >= MAX_CART_LINES) {
            status = Component.translatable("gui.hexspoon.logistics.err_cart_full", MAX_CART_LINES)
            return
        }
        val next = (old + amount).coerceIn(0, entry.count())
        if (next <= 0) {
            cart.remove(entryIndex)
        } else {
            cart[entryIndex] = next
        }
        status = null
    }

    private fun removeFromCart(entryIndex: Int, amount: Int) {
        val old = cart[entryIndex] ?: return
        val next = old - amount
        if (next <= 0) {
            cart.remove(entryIndex)
        } else {
            cart[entryIndex] = next
        }
        status = null
    }

    private fun cartCount(entryIndex: Int): Int = cart[entryIndex] ?: 0

    private fun requestRefresh() {
        HexSpoonNetworking.sendToServer(MsgLogisticsRefreshC2S(networkId))
        status = Component.translatable("gui.hexspoon.logistics.refreshing")
    }

    private fun requestOrder() {
        val address = addressText.trim()
        if (cart.isEmpty()) {
            status = Component.translatable("gui.hexspoon.logistics.err_empty")
            return
        }
        if (address.isEmpty()) {
            status = Component.translatable("gui.hexspoon.logistics.err_address")
            return
        }
        val lines = cart.entries.map { (index, count) -> LogisticsBridge.OrderLine(index, count) }
        HexSpoonNetworking.sendToServer(MsgLogisticsOrderC2S(networkId, address, lines))
        status = Component.translatable("gui.hexspoon.logistics.sent")
    }

    // ---------------------------------------------------------------- rendering

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, 0x88000000.toInt())
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(ox - 1, oy - 1, ox + PANEL_W + 1, oy + PANEL_H + 1, PANEL_BORDER)
        graphics.fill(ox, oy, ox + PANEL_W, oy + PANEL_H, PANEL_BG)
        graphics.centeredText(font, title, ox + PANEL_W / 2, oy + 7, ACCENT)

        drawGrid(graphics, mouseX, mouseY)
        drawInfo(graphics)
        drawCart(graphics, mouseX, mouseY)
        drawButton(graphics, refreshX, addressY, 52, mouseX, mouseY, "gui.hexspoon.logistics.refresh")
        drawButton(graphics, sendX, addressY, 50, mouseX, mouseY, "gui.hexspoon.logistics.send")
        status?.let { graphics.text(font, it.string, ox + 12, oy + 238, STATUS, false) }

        // 最后渲染 EditBox 等控件，保证它们绘制在面板之上
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)

        drawTooltips(graphics, mouseX, mouseY)
    }

    private fun drawGrid(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.fill(gridX - 1, gridY - 1, gridX + gridW + 1, gridY + gridH + 1, LIST_BORDER)
        graphics.fill(gridX, gridY, gridX + gridW, gridY + gridH, LIST_BG)
        for (row in 0 until GRID_ROWS) {
            for (col in 0 until GRID_COLS) {
                val listIndex = (scrollRow + row) * GRID_COLS + col
                if (listIndex >= filtered.size) continue
                val indexed = filtered[listIndex]
                val entry = indexed.value
                val cellX = gridX + col * CELL
                val cellY = gridY + row * CELL
                val hover = isIn(mouseX, mouseY, cellX, cellY, CELL, CELL)
                if (hover) {
                    graphics.fill(cellX, cellY, cellX + CELL, cellY + CELL, SLOT_HOVER)
                }
                if (cartCount(indexed.index) > 0) {
                    graphics.fill(cellX, cellY, cellX + CELL, cellY + 1, ACCENT)
                    graphics.fill(cellX, cellY + CELL - 1, cellX + CELL, cellY + CELL, ACCENT)
                    graphics.fill(cellX, cellY, cellX + 1, cellY + CELL, ACCENT)
                    graphics.fill(cellX + CELL - 1, cellY, cellX + CELL, cellY + CELL, ACCENT)
                }
                graphics.item(entry.stack(), cellX + 1, cellY + 1)
                if (entry.count() > 1) {
                    graphics.itemDecorations(font, entry.stack(), cellX + 1, cellY + 1, formatCount(entry.count()))
                }
            }
        }
        // 滚动条
        if (maxScrollRow() > 0) {
            val trackX = gridX + gridW + 3
            graphics.fill(trackX, gridY, trackX + 3, gridY + gridH, SCROLL_TRACK)
            val thumbH = max(12, gridH * GRID_ROWS / (GRID_ROWS + maxScrollRow()))
            val thumbY = gridY + (gridH - thumbH) * scrollRow / maxScrollRow()
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, ACCENT)
        }
    }

    private fun drawInfo(graphics: GuiGraphicsExtractor) {
        val infoX = ox + 12
        graphics.text(
            font,
            Component.translatable("gui.hexspoon.logistics.links", contributingLinks).string,
            infoX, oy + 142, TEXT, false,
        )
        graphics.text(font, Component.translatable("gui.hexspoon.logistics.hint1").string, infoX, oy + 154, MUTED, false)
        graphics.text(font, Component.translatable("gui.hexspoon.logistics.hint2").string, infoX, oy + 166, MUTED, false)
        graphics.text(
            font,
            Component.translatable("gui.hexspoon.logistics.network", networkId.toString().take(8)).string,
            infoX, oy + 180, MUTED, false,
        )
    }

    private fun drawCart(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.fill(cartX - 1, cartY - 1, cartX + CART_W + 1, oy + 208, LIST_BORDER)
        graphics.fill(cartX, cartY, cartX + CART_W, oy + 207, LIST_BG)
        graphics.text(font, Component.translatable("gui.hexspoon.logistics.cart").string, cartX + 4, cartY + 4, ACCENT, false)
        if (cart.isEmpty()) {
            graphics.text(font, Component.translatable("gui.hexspoon.logistics.cart_empty").string, cartX + 4, cartListY + 4, MUTED, false)
            return
        }
        var total = 0
        var row = 0
        for ((entryIndex, count) in cart) {
            if (row >= CART_ROWS) break
            val entry = entries.getOrNull(entryIndex) ?: continue
            val rowY = cartListY + row * 16
            if (isIn(mouseX, mouseY, cartX, rowY, CART_W, 16)) {
                graphics.fill(cartX, rowY, cartX + CART_W, rowY + 16, SLOT_HOVER)
            }
            graphics.item(entry.stack(), cartX + 2, rowY)
            val name = trimToWidth(entry.stack().hoverName.string, CART_W - 20 - 52)
            graphics.text(font, name, cartX + 20, rowY + 4, TEXT, false)
            val countText = "× $count"
            graphics.text(font, countText, cartX + CART_W - 4 - font.width(countText), rowY + 4, ACCENT, false)
            total += count
            row++
        }
        graphics.text(
            font,
            Component.translatable("gui.hexspoon.logistics.total", total).string,
            cartX + 4, oy + 190, MUTED, false,
        )
    }

    private fun drawButton(
        graphics: GuiGraphicsExtractor,
        x: Int, y: Int, w: Int, mouseX: Int, mouseY: Int, key: String,
    ) {
        val hover = isIn(mouseX, mouseY, x, y, w, BUTTON_H)
        graphics.fill(x, y, x + w, y + BUTTON_H, if (hover) BUTTON_HOVER else BUTTON_BG)
        graphics.fill(x, y, x + w, y + 1, PANEL_BORDER)
        graphics.centeredText(font, Component.translatable(key).string, x + w / 2, y + 4, TEXT)
    }

    private fun drawTooltips(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (isIn(mouseX, mouseY, gridX, gridY, gridW, gridH)) {
            val col = (mouseX - gridX) / CELL
            val row = (mouseY - gridY) / CELL
            val listIndex = (scrollRow + row) * GRID_COLS + col
            if (listIndex in filtered.indices) {
                val entry = filtered[listIndex].value
                graphics.setTooltipForNextFrame(
                    font,
                    Component.translatable("gui.hexspoon.logistics.tooltip", entry.stack().hoverName, entry.count()),
                    mouseX, mouseY,
                )
            }
            return
        }
        if (isIn(mouseX, mouseY, cartX, cartListY, CART_W, CART_ROWS * 16)) {
            val row = (mouseY - cartListY) / 16
            val line = cart.entries.elementAtOrNull(row) ?: return
            val entry = entries.getOrNull(line.key) ?: return
            graphics.setTooltipForNextFrame(
                font,
                Component.translatable("gui.hexspoon.logistics.tooltip_cart", entry.stack().hoverName, line.value, entry.count()),
                mouseX, mouseY,
            )
        }
    }

    private fun formatCount(count: Int): String = if (count > 9999) "9999+" else count.toString()

    private fun trimToWidth(text: String, maxWidth: Int): String {
        if (font.width(text) <= maxWidth) return text
        var result = text
        while (result.length > 1 && font.width("$result…") > maxWidth) {
            result = result.dropLast(1)
        }
        return "$result…"
    }

    // ---------------------------------------------------------------- input

    private fun isIn(mx: Int, my: Int, x: Int, y: Int, w: Int, h: Int) =
        mx >= x && mx < x + w && my >= y && my < y + h

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) {
            return true
        }
        setFocused(null)
        val mx = event.x.toInt()
        val my = event.y.toInt()
        val button = event.button()

        if (button == 0 && isIn(mx, my, refreshX, addressY, 52, BUTTON_H)) {
            requestRefresh()
            return true
        }
        if (button == 0 && isIn(mx, my, sendX, addressY, 50, BUTTON_H)) {
            requestOrder()
            return true
        }

        if (isIn(mx, my, gridX, gridY, gridW, gridH)) {
            val col = (mx - gridX) / CELL
            val row = (my - gridY) / CELL
            val listIndex = (scrollRow + row) * GRID_COLS + col
            if (listIndex in filtered.indices) {
                val entryIndex = filtered[listIndex].index
                when (button) {
                    0 -> addToCart(entryIndex, if (event.hasShiftDown()) 64 else 1)
                    1 -> removeFromCart(entryIndex, 1)
                }
            }
            return true
        }

        if (isIn(mx, my, cartX, cartListY, CART_W, CART_ROWS * 16)) {
            val row = (my - cartListY) / 16
            val line = cart.entries.elementAtOrNull(row) ?: return true
            when (button) {
                0 -> addToCart(line.key, if (event.hasShiftDown()) 64 else 1)
                1 -> removeFromCart(line.key, 1)
            }
            return true
        }

        return false
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        val mx = mouseX.toInt()
        val my = mouseY.toInt()
        if (isIn(mx, my, gridX, gridY, gridW, gridH) && maxScrollRow() > 0) {
            scrollRow = (scrollRow + if (scrollY > 0) -1 else 1).coerceIn(0, maxScrollRow())
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if ((event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) && focused === addressBox) {
            requestOrder()
            return true
        }
        return super.keyPressed(event)
    }

    companion object {
        private const val PANEL_W = 440
        private const val PANEL_H = 252
        private const val GRID_COLS = 9
        private const val GRID_ROWS = 5
        private const val CELL = 18
        private const val CART_W = 242
        private const val CART_ROWS = 9
        private const val MAX_CART_LINES = CART_ROWS
        private const val BUTTON_H = 16

        private const val PANEL_BG = 0xF01A1226.toInt()
        private const val PANEL_BORDER = 0xFF8D6ACC.toInt()
        private const val LIST_BG = 0xFF100A1E.toInt()
        private const val LIST_BORDER = 0xFF3A2D52.toInt()
        private const val SLOT_HOVER = 0xFF35264F.toInt()
        private const val SCROLL_TRACK = 0xFF2A1E40.toInt()
        private const val BUTTON_BG = 0xFF2A1E40.toInt()
        private const val BUTTON_HOVER = 0xFF43305F.toInt()
        private const val ACCENT = 0xFFE0B04A.toInt()
        private const val TEXT = 0xFFEAD9FF.toInt()
        private const val MUTED = 0xFFA792C9.toInt()
        private const val STATUS = 0xFFF5D78E.toInt()
    }
}
