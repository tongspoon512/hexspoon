package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getDouble
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.api.HexSpoonConfig
import dev.hexspoon.sanity.SanityManager
import dev.hexspoon.sanity.SanityTruthVerse
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.server.level.ServerPlayer
import kotlin.math.max
import kotlin.math.min

/**
 * 反转术式：出栈数值 n（非零，绝对值上限由配置限制）。
 * n > 0：燃烧 n 点理智，换取生命治疗；n < 0：消耗生命换取 |n| 点理智恢复。
 */
object OpSanityReversal : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val n = args.getDouble(0, argc)
        if (n == 0.0) {
            return SpellAction.Result(Spell(player, 0.0, 0.0), 0L, listOf())
        }
        val cfg = HexSpoonConfig.server().sanity()
        val maxConv = cfg.getReversalMaxConvert()
        val cost = 2L * MediaConstants.DUST_UNIT

        return if (n > 0.0) {
            val req = min(n, maxConv)
            if (!player.isCreative && SanityManager.getSanity(player) < req - 1e-4) {
                throw MishapDisallowedSpell("sanity_low", null)
            }
            var heal = req * cfg.getReversalSanityToHealth()
            if (SanityTruthVerse.hasVerse(player, 7)) {
                heal *= 1.25
            }
            SpellAction.Result(
                Spell(player, -req, heal),
                cost,
                listOf(ParticleSpray.burst(player.position().add(0.0, 1.0, 0.0), 0.7))
            )
        } else {
            val points = min(-n, maxConv)
            val healthCost = max(2.0, points * cfg.getReversalHealthPerSanity())
            if (!player.isCreative && player.health - healthCost < 2.0) {
                throw MishapDisallowedSpell("sanity_reversal_low_health", null)
            }
            SpellAction.Result(
                Spell(player, points, -healthCost),
                cost,
                listOf(ParticleSpray.burst(player.position().add(0.0, 1.0, 0.0), 0.7))
            )
        }
    }

    private data class Spell(val player: ServerPlayer, val sanityDelta: Double, val healthDelta: Double) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!player.isAlive) return
            val level = env.world
            if (healthDelta < 0.0 && !player.isCreative) {
                player.hurtServer(level, level.damageSources().magic(), (-healthDelta).toFloat())
            }
            SanityManager.applyReversalSanity(player, sanityDelta)
            if (healthDelta > 0.0) {
                player.heal(healthDelta.toFloat())
            }
            level.playSound(null, player.x, player.y, player.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, if (sanityDelta > 0) 1.3f else 0.8f)
        }
    }
}
