package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPlayer
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer

/**
 * 精神冲击：出栈一个玩家实体 iota，消耗媒质与自身少量理智，对目标玩家造成一次理智伤害。
 * 被命中的玩家会获得短暂「心智韧性」，期间再次中招只受削弱后的伤害。
 */
object OpPsychicShock : SpellAction {
    override val argc = 1
    private const val MEDIA_COST = 4L * MediaConstants.DUST_UNIT

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        if (!HexSpoonConfig.server().sanity().getEnablePsychicShock()) {
            throw MishapDisallowedSpell("psychic_shock_disabled", null)
        }
        val target = args.getPlayer(0, argc)
        env.assertEntityInRange(target)
        return SpellAction.Result(
            Spell(caster, target),
            MEDIA_COST,
            listOf(ParticleSpray.burst(target.position().add(0.0, 1.0, 0.0), 0.8, 12))
        )
    }

    private data class Spell(
        val caster: ServerPlayer,
        val target: ServerPlayer,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!caster.isAlive || !target.isAlive) return
            SanityManager.applyPsychicShock(caster, target)
        }
    }
}
