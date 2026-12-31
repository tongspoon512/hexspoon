package dev.hexspoon.actions.spells.great

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getDoubleBetween
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.casting.actions.spells.domain.DomainCastEnv
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.LivingEntity

/**
 * 无量空处：只能由领域释放。出栈「实体 + 代表秒数的数值 iota」。
 * 消耗 30 + 0.1 × 秒数 个紫水晶粉；普通实体持续完整秒数，玩家身上时长减半。
 */
object OpInfiniteVoid : SpellAction {
    private const val MIN_SECONDS = 0.1
    private const val MAX_SECONDS = 120.0
    private const val BASE_DUST = 30.0
    private const val DUST_PER_SECOND = 0.1

    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        if (env !is DomainCastEnv) {
            throw MishapDisallowedSpell("not_domain", null)
        }
        val entity = args.getLivingEntityButNotArmorStand(0, this.argc)
        env.assertEntityInRange(entity)
        val seconds = args.getDoubleBetween(1, MIN_SECONDS, MAX_SECONDS, this.argc)
        val cost = Math.round((BASE_DUST + DUST_PER_SECOND * seconds) * MediaConstants.DUST_UNIT)

        return SpellAction.Result(
            Spell(entity, seconds),
            cost,
            listOf(ParticleSpray.burst(entity.position(), 2.0, 40))
        )
    }

    private data class Spell(val entity: LivingEntity, val seconds: Double) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val level = env.world as? ServerLevel ?: return
            if (!this.entity.isAlive) return
            InfinityVoidField.apply(level, this.entity, this.seconds)
        }
    }
}
