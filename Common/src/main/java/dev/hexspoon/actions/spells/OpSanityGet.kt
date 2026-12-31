package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.asActionResult
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.sanity.SanityManager
import net.minecraft.server.level.ServerPlayer

/**
 * 理智之精思：不取栈参数，压入施法者当前理智百分比（0~100）的数值 iota。
 */
object OpSanityGet : ConstMediaAction {
    override val argc = 0
    override val mediaCost: Long = MediaConstants.DUST_UNIT / 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        return SanityManager.getSanityPercent(player).asActionResult
    }
}
