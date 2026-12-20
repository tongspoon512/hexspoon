package dev.hexspoon.client.gui

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Client-side pattern aliases, stored per game instance in `config/hexcasting_aliases.json`. */
internal object PatternAliases {
    private var loaded = false
    /** 读取失败时禁止保存，避免用空/残缺内容覆盖用户原有文件。 */
    private var loadFailed = false
    private val aliases = HashMap<String, String>()
    private val gson = GsonBuilder().setPrettyPrinting().create()

    private fun path(): Path =
        Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("hexcasting_aliases.json")

    private fun ensureLoaded() {
        if (loaded) return
        val file = path()
        if (!Files.exists(file)) {
            loaded = true
            return
        }
        val parsed = HashMap<String, String>()
        try {
            Files.newBufferedReader(file).use { reader ->
                val json = JsonParser.parseReader(reader).asJsonObject
                for ((id, value) in json.entrySet()) {
                    val alias = value.asString
                    if (alias.isNotBlank()) parsed[id] = alias
                }
            }
            // 只有完整解析成功后才替换内存数据并标记已加载
            aliases.putAll(parsed)
            loaded = true
        } catch (e: Exception) {
            loadFailed = true
            loaded = true
        }
    }

    fun get(id: String): String? {
        ensureLoaded()
        return aliases[id]
    }

    fun put(id: String, alias: String) {
        ensureLoaded()
        if (alias.isBlank()) aliases.remove(id) else aliases[id] = alias.trim()
        save()
    }

    fun nameOf(id: String, nameKey: String): Component {
        val alias = get(id)
        return if (alias != null) Component.literal(alias) else Component.translatable(nameKey)
    }

    private fun save() {
        if (loadFailed) return
        runCatching {
            val file = path()
            Files.createDirectories(file.parent)
            val json = JsonObject()
            for ((id, alias) in aliases) json.addProperty(id, alias)
            // 先写临时文件再原子替换，避免写入中途失败损坏原文件
            val temp = Files.createTempFile(file.parent, "hexcasting_aliases", ".tmp")
            try {
                Files.writeString(temp, gson.toJson(json))
                try {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (e: AtomicMoveNotSupportedException) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temp)
            }
        }
    }
}
