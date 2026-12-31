package dev.hexspoon.api

import at.petrak.hexcasting.api.misc.MediaConstants
import dev.drtheo.spellwheel.config.SpellWheelConfig
import dev.hexspoon.config.SanityServerConfig
import net.minecraft.resources.Identifier

/**
 * HexSpoon 自己的服务器/客户端配置访问层。
 *
 * 这些字段原本并入 HexCasting 的 `HexConfig`，拆分后独立到本模组，
 * 通过 Cloth Config 在各加载器上生成 `config/hexspoon/{server,client}.json`。
 */
object HexSpoonConfig {
    const val DEFAULT_MAX_CASSETTES = 6

    const val DEFAULT_PERSONAL_MEDIA_POOL = true
    @JvmField
    val DEFAULT_PERSONAL_MEDIA_MAX = (10 * MediaConstants.CRYSTAL_UNIT).toInt()
    @JvmField
    val DEFAULT_PERSONAL_MEDIA_REGEN_STEP = MediaConstants.SHARD_UNIT.toInt()
    const val DEFAULT_PERSONAL_MEDIA_REGEN_INTERVAL = 20
    const val DEFAULT_PERSONAL_MEDIA_AFTER_ENLIGHTENED = true
    const val DEFAULT_ENABLES_MIND_ENV_ACTIONS = true
    const val DEFAULT_BYPASSES_SILENCED_ENV_RESTRICTIONS = false
    const val DEFAULT_SHOW_DELAYED_SPELL_ERRORS = true

    const val MIN_MAX_MATRIX_SIZE = 1
    const val MAX_MAX_MATRIX_SIZE = 1024
    const val DEFAULT_MAX_MATRIX_SIZE = 144

    const val MIN_MAX_STRING_LENGTH = 1
    const val MAX_MAX_STRING_LENGTH = 65536
    const val DEFAULT_MAX_STRING_LENGTH = 1728

    const val DEFAULT_SET_BLOCK_STRING_COST = 0.01
    const val DEFAULT_NAME_COST = 0.01

    /** /hexParse 主命令所需权限等级，默认 0（无需作弊/OP）。 */
    const val DEFAULT_HEX_PARSE_PERMISSION_LEVEL = 0
    /** /hexParse share 所需权限等级，单独限制，默认 0（无需作弊/OP）。 */
    const val DEFAULT_HEX_PARSE_SHARE_PERMISSION_LEVEL = 0

    const val DEFAULT_GRID_SPACING = 1.0
    const val DEFAULT_PATTERN_AUTOCOMPLETE_COUNT = 5
    const val DEFAULT_SHOW_PATTERN_DOCS_IN_AUTOCOMPLETE = true

    /** 实体查询类法术允许的最大半径（格）。 */
    const val DEFAULT_MAX_ENTITY_QUERY_RADIUS = 64.0

    /**
     * 实体查询半径上限。平台配置实现可以覆盖该值；默认值不小于常用施法范围。
     */
    @JvmField
    var maxEntityQueryRadius: Double = DEFAULT_MAX_ENTITY_QUERY_RADIUS

    @JvmField
    val DEFAULT_IDLE_TRANSFIGURATION_BLACKLIST: List<String> = listOf(
        "minecraft:wither",
        "minecraft:ender_dragon",
        "minecraft:warden",
        "minecraft:elder_guardian",
    )

    interface ServerAccess {
        /** 理智值系统服务端配置（位于 server.json 的 sanity 节点）。 */
        fun sanity(): SanityServerConfig = SanityServerConfig()

        fun maxCassettes(): Int = DEFAULT_MAX_CASSETTES

        fun personalMediaPool(): Boolean = DEFAULT_PERSONAL_MEDIA_POOL
        fun personalMediaMax(): Int = DEFAULT_PERSONAL_MEDIA_MAX
        fun personalMediaRegenStep(): Int = DEFAULT_PERSONAL_MEDIA_REGEN_STEP
        fun personalMediaRegenInterval(): Int = DEFAULT_PERSONAL_MEDIA_REGEN_INTERVAL
        fun personalMediaAfterEnlightened(): Boolean = DEFAULT_PERSONAL_MEDIA_AFTER_ENLIGHTENED

        fun enablesMindEnvActions(): Boolean = DEFAULT_ENABLES_MIND_ENV_ACTIONS
        fun bypassesSilencedEnvRestrictions(): Boolean = DEFAULT_BYPASSES_SILENCED_ENV_RESTRICTIONS
        fun showDelayedSpellErrors(): Boolean = DEFAULT_SHOW_DELAYED_SPELL_ERRORS

        fun maxMatrixSize(): Int = DEFAULT_MAX_MATRIX_SIZE
        fun maxStringLength(): Int = DEFAULT_MAX_STRING_LENGTH
        fun setBlockStringCost(): Double = DEFAULT_SET_BLOCK_STRING_COST
        fun nameCost(): Double = DEFAULT_NAME_COST

        /** /hexParse 主命令权限等级。 */
        fun hexParsePermissionLevel(): Int = DEFAULT_HEX_PARSE_PERMISSION_LEVEL

        /** /hexParse share 子命令权限等级。 */
        fun hexParseSharePermissionLevel(): Int = DEFAULT_HEX_PARSE_SHARE_PERMISSION_LEVEL

        /** 无为转变的白名单；为空表示所有非免疫生物都适用。 */
        fun idleTransfigurationWhitelist(): List<String> = emptyList()

        /** 无为转变的免疫生物；凋灵与末影龙在代码中额外硬编码免疫。 */
        fun idleTransfigurationBlacklist(): List<String> = DEFAULT_IDLE_TRANSFIGURATION_BLACKLIST
    }

    interface ClientAccess {
        fun patternAutocompleteCount(): Int = DEFAULT_PATTERN_AUTOCOMPLETE_COUNT
        fun showPatternDocsInAutocomplete(): Boolean = DEFAULT_SHOW_PATTERN_DOCS_IN_AUTOCOMPLETE

        /** 法术轮盘配置；服务端安全数据对象，由平台 client 配置持有。 */
        fun spellWheel(): SpellWheelConfig = SpellWheelConfig()

        /** 保存客户端配置；只读实现可忽略。 */
        fun save() {}
    }

    private object DefaultServer : ServerAccess
    private object DefaultClient : ClientAccess {
        private val spellWheel = SpellWheelConfig()
        override fun spellWheel(): SpellWheelConfig = spellWheel
    }

    @Volatile
    private var serverImpl: ServerAccess? = null

    @Volatile
    private var clientImpl: ClientAccess? = null

    @JvmStatic
    fun server(): ServerAccess = serverImpl ?: DefaultServer

    @JvmStatic
    fun client(): ClientAccess = clientImpl ?: DefaultClient

    @JvmStatic
    fun setServer(impl: ServerAccess?) {
        serverImpl = impl
    }

    @JvmStatic
    fun setClient(impl: ClientAccess?) {
        clientImpl = impl
    }

    /** 与 HexConfig.anyMatch 相同：判断 Identifier 是否出现在配置的字符串列表里。 */
    @JvmStatic
    fun anyMatch(keys: List<String>, key: Identifier?): Boolean {
        if (key == null) {
            return false
        }
        for (s in keys) {
            val id = Identifier.tryParse(s) ?: continue
            if (id == key) {
                return true
            }
        }
        return false
    }
}
