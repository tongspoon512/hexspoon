package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer

/**
 * 灵视：出栈一个正数 n（秒，1~120），给予施法者 n 秒灵视，可看到半径 64 格内的紫水晶母岩。
 * 媒质消耗为 0.5 * n 紫水晶粉。
 */
object OpClairvoyance : SpellAction {
    override val argc = 1
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 120

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val seconds = args.getIntBetween(0, MIN_SECONDS, MAX_SECONDS, argc)
        val cost = seconds.toLong() * MediaConstants.DUST_UNIT / 2L
        return SpellAction.Result(
            Spell(player, seconds),
            cost,
            listOf(ParticleSpray.burst(player.position().add(0.0, 1.0, 0.0), 0.8))
        )
    }

    private data class Spell(val player: ServerPlayer, val seconds: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!player.isAlive) return
            SanityManager.startClairvoyance(player, seconds)
        }
    }
}
