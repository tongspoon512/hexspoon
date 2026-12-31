package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPositiveDoubleUnderInclusive
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer
import kotlin.math.roundToLong

/**
 * 守心之策略：出栈一个正数 iota（请求恢复的理智点数），按实际生效量扣除媒质并恢复理智。
 * 理智已满或请求量为 0 时不消耗媒质。
 */
object OpSanityStabilize : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val cfg = HexSpoonConfig.server().sanity()
        val max = SanityManager.getMaxSanity(player)
        val requested = args.getPositiveDoubleUnderInclusive(0, max, argc)
        if (!cfg.getEnabled()) {
            return SpellAction.Result(Spell(player, 0.0), 0L, listOf())
        }
        val missing = (max - SanityManager.getSanity(player)).coerceAtLeast(0.0)
        val actual = minOf(requested, missing)
        if (actual <= 1e-6) {
            return SpellAction.Result(Spell(player, 0.0), 0L, listOf())
        }
        val cost = (actual * MediaConstants.DUST_UNIT / 4.0).roundToLong().coerceAtLeast(1L)
        return SpellAction.Result(
            Spell(player, actual),
            cost,
            listOf(ParticleSpray.burst(player.position().add(0.0, 1.0, 0.0), 0.6))
        )
    }

    private data class Spell(val player: ServerPlayer, val amount: Double) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!player.isAlive) return
            SanityManager.restoreSanity(player, amount)
        }
    }
}
