package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.misc.MediaConstants
import dev.hexspoon.curse.CurseStrikeManager
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity

/**
 * 咒力打击：出栈一个实体 iota，消耗 5 紫水晶粉。
 * 若同一 tick 内施术者对该实体造成了物理（近战）伤害，则原本的物理伤害不起效，
 * 改为在 tick 末合并为 (物理伤害 + 5)^2.5 的「黑闪」伤害；否则仅造成 5 点伤害。
 */
object OpCurseStrike : SpellAction {
    override val argc = 1
    private const val MEDIA_COST = 5L * MediaConstants.DUST_UNIT

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val target = args.getLivingEntityButNotArmorStand(0, argc)
        env.assertEntityInRange(target)
        return SpellAction.Result(
            Spell(caster, target),
            MEDIA_COST,
            listOf(ParticleSpray.burst(target.position().add(0.0, target.bbHeight / 2.0, 0.0), 0.8, 12))
        )
    }

    private data class Spell(
        val caster: ServerPlayer,
        val target: LivingEntity,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!caster.isAlive) return
            CurseStrikeManager.onCast(caster, target)
        }
    }
}
