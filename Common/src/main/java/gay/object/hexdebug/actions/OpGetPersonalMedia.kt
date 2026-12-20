package gay.`object`.hexdebug.actions

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import gay.`object`.hexdebug.media.HexDebugAttributes
import gay.`object`.hexdebug.media.PersonalManaHolder
import net.minecraft.world.entity.ai.attributes.Attribute

/**
 * Reads the caster's personal media attribute. Ported from HexOverpowered's {@code get_personal_media}.
 */
class OpGetPersonalMedia(private val attr: Attribute) : ConstMediaAction {
    override val argc = 0

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val caster = env.caster
        // 池未启用或玩家未启迪时，个人媒质对外视为 0，避免返回属性哨兵值
        if (caster == null || !PersonalManaHolder.enablesManaForPlayer(caster)) {
            return listOf(DoubleIota(0.0))
        }
        val value = if (attr === HexDebugAttributes.PERSONAL_MEDIA) {
            // 统一通过 PersonalManaHolder 读取，确保哨兵值会被 tryContinue() 替换
            PersonalManaHolder.get(caster)?.getMedia()?.toDouble() ?: 0.0
        } else {
            caster.getAttributeValue(HexDebugAttributes.holder(attr))
        }
        return listOf(DoubleIota(value))
    }
}
