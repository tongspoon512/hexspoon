package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer

/**
 * 燃思之策略：出栈 1~30（秒），开启持续指定时长的燃思状态。
 * 状态持续期间，任意施法在扣完可用媒质后仍有未付清余量时，按汇率燃烧理智抵扣（保底理智线不烧穿失神阈值）。
 */
object OpSanityBurn : SpellAction {
    override val argc = 1
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 30

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val seconds = args.getIntBetween(0, MIN_SECONDS, MAX_SECONDS, argc)
        val cfg = HexSpoonConfig.server().sanity()
        if (!cfg.getEnabled() || !cfg.getEnableSanityBurn()) {
            throw MishapDisallowedSpell("sanity_burn_disabled", null)
        }
        val cost = 3L * MediaConstants.DUST_UNIT
        return SpellAction.Result(
            Spell(player, seconds),
            cost,
            listOf(ParticleSpray.burst(player.position().add(0.0, 1.2, 0.0), 0.8))
        )
    }

    private data class Spell(val player: ServerPlayer, val seconds: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!player.isAlive) return
            SanityManager.startSanityBurn(player, seconds.toDouble())
        }
    }
}
