package at.petrak.hexcasting.client.gui

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.advancements.AdvancementProgress
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientAdvancements
import net.minecraft.client.resources.language.I18n
import net.minecraft.resources.Identifier
import java.lang.reflect.Field

/** One guidebook page describing a pattern: its stack signature and prose. */
internal data class PatternDoc(val args: String, val desc: String)

/**
 * Index of the guidebook's `hexcasting:pattern` pages, keyed by action id, plus the
 * advancement that unlocks each action. The autocomplete list uses this to show the
 * implementation args/description and to hide patterns the player has not unlocked yet.
 *
 * 书本体由 Patchouli 负责渲染，这里只读取同一份 JSON 作为索引，避免依赖客户端书界面。
 */
internal object PatternDocs {
    private const val LANG = "en_us"
    private const val ROOT = "patchouli_books/thehexbook"

    private var docs: Map<String, List<PatternDoc>>? = null
    private var locks: Map<String, String>? = null

    /**
     * `ClientAdvancements` exposes no progress accessor, so grab its progress map directly.
     * If the field cannot be found the lock filter is simply disabled.
     */
    private val progressField: Field? by lazy {
        runCatching {
            ClientAdvancements::class.java.declaredFields
                .firstOrNull { Map::class.java.isAssignableFrom(it.type) && !it.isSynthetic }
                ?.apply { isAccessible = true }
        }.getOrNull()
    }

    /**
     * 书的 JSON 里有些语言键写成 `.../const/true`，而 lang 里是 `.../const/.true`，
     * 这里用“去掉 / 与 : 后多余的点”做归一化索引。
     */
    private val langKeys: Map<String, String> by lazy {
        val out = HashMap<String, String>()
        val res = Minecraft.getInstance().resourceManager
            .getResource(Identifier.fromNamespaceAndPath("hexcasting", "lang/$LANG.json"))
            .orElse(null) ?: return@lazy out
        runCatching {
            res.openAsReader().use { reader ->
                JsonParser.parseReader(reader).asJsonObject.keySet()
                    .forEach { out[canonical(it)] = it }
            }
        }
        out
    }

    private fun canonical(key: String): String = key.replace("/.", "/").replace(":.", ":")

    private fun translate(key: String): String {
        if (key.isBlank()) return ""
        if (I18n.exists(key)) return I18n.get(key)
        langKeys[canonical(key)]?.let { if (I18n.exists(it)) return I18n.get(it) }
        return key
    }

    private fun ensureIndexed() {
        if (docs != null) return
        val docMap = HashMap<String, MutableList<PatternDoc>>()
        val lockMap = HashMap<String, String>()
        val manager = Minecraft.getInstance().resourceManager
        val resources = manager.listResources("$ROOT/$LANG/entries") { path ->
            path.path.endsWith(".json")
        }
        for (resource in resources.values) {
            val json = runCatching {
                resource.openAsReader().use { JsonParser.parseReader(it) as? JsonObject }
            }.getOrNull() ?: continue
            val advancement = json.string("advancement").ifBlank { null }
            json.getAsJsonArray("pages")?.forEach { element ->
                if (!element.isJsonObject) return@forEach
                val page = element.asJsonObject
                if (page.string("type") != "hexcasting:pattern") return@forEach
                val opId = page.string("op_id").ifBlank { page.string("anchor") }
                if (opId.isBlank()) return@forEach
                docMap.getOrPut(opId) { ArrayList() }
                    .add(PatternDoc(formatArgs(page.string("input"), page.string("output")),
                        cleanText(translate(page.string("text")))))
                // 同一操作可能在多个条目里出现，取第一个条目的进度作为解锁条件
                advancement?.let { lockMap.putIfAbsent(opId, it) }
            }
        }
        docs = docMap
        locks = lockMap
    }

    fun docsOf(actionId: String): List<PatternDoc> {
        ensureIndexed()
        return docs?.get(actionId).orEmpty()
    }

    /** Whether the guidebook entry that documents [actionId] is still locked by an advancement. */
    fun isLocked(actionId: String): Boolean {
        ensureIndexed()
        val advancementId = locks?.get(actionId) ?: return false
        val field = progressField ?: return false
        val connection = Minecraft.getInstance().connection ?: return false
        // Fail open: if the client cannot tell us about the advancement, don't hide the pattern.
        val holder = connection.advancements.get(Identifier.tryParse(advancementId) ?: return false)
            ?: return false
        val progress = runCatching { field.get(connection.advancements) }.getOrNull()
        val entry = (progress as? Map<*, *>)?.get(holder) as? AdvancementProgress ?: return false
        return !entry.isDone
    }

    private fun formatArgs(input: String, output: String): String = when {
        input.isBlank() && output.isBlank() -> ""
        input.isBlank() -> "\u2192 $output"
        output.isBlank() -> "$input \u2192"
        else -> "$input \u2192 $output"
    }

    /** Strip the guidebook's `$(...)` markup and mask the underscores it uses for emphasis. */
    private fun cleanText(text: String): String =
        text.replace(Regex("\\$\\([^)]*\\)|/\\$"), "")
            .replace(Regex("[\\s^]_"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun JsonObject.string(key: String): String {
        val element = this.get(key) ?: return ""
        return if (element.isJsonPrimitive) element.asString else ""
    }
}
