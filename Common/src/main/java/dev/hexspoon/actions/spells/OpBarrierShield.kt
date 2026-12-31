package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer

/**
 * 屏障护盾：不取栈参数，消耗紫水晶粉获得一段时间护盾：
 * 下一次精神冲击伤害减半，且期间身处他人领域的理智损耗减半。
 */
object OpBarrierShield : SpellAction {
    override val argc = 0
    private const val MEDIA_COST = 4L * MediaConstants.DUST_UNIT

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        if (!HexSpoonConfig.server().sanity().getEnableBarrierShield()) {
            throw MishapDisallowedSpell("barrier_shield_disabled", null)
        }
        return SpellAction.Result(
            Spell(caster),
            MEDIA_COST,
            listOf(ParticleSpray.burst(caster.position().add(0.0, 1.0, 0.0), 0.9, 16))
        )
    }

    private data class Spell(val caster: ServerPlayer) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!caster.isAlive) return
            SanityManager.startBarrierShield(caster)
        }
    }
}
