package ram.talia.moreiotas.common.casting.actions.strings

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.PatternShapeMatch
import at.petrak.hexcasting.api.casting.asActionResult
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPattern
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.mod.HexTags
import at.petrak.hexcasting.api.utils.isOfTag
import at.petrak.hexcasting.common.casting.PatternRegistryManifest
import at.petrak.hexcasting.xplat.IXplatAbstractions
import ram.talia.moreiotas.api.asActionResult

/**
 * 取一个图案 iota，返回该图案对应的动作名称；未知图案返回 Null。
 */
object OpActionString : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pattern = args.getPattern(0, argc)

        // 特殊图案（括号/转义/撤销）现在也是普通 Action，统一走 matchPattern 与动作 i18n 键
        val action = PatternRegistryManifest.matchPattern(pattern, env) ?: return null.asActionResult

        return when (action) {
            is PatternShapeMatch.Normal -> HexAPI.instance().getActionI18n(
                action.key,
                isOfTag(
                    IXplatAbstractions.INSTANCE.actionRegistry,
                    action.key,
                    HexTags.Actions.REQUIRES_ENLIGHTENMENT
                )
            ).string.asActionResult
            is PatternShapeMatch.Special -> action.handler.name.string.asActionResult
            else -> null.asActionResult
        }
    }
}
