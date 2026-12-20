package at.petrak.hexcasting.common.casting.actions.spells.domain

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.SpellList
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import dev.hexspoon.api.casting.getArea
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * 沙利叶之策略：领域 + 咒术列表 → 开始释放。
 */
object OpSarielStrategy : SpellAction {
    override val argc = 2

    /** 嵌套列表的最大深度，避免极端嵌套在定时施法中引发栈溢出。 */
    private const val MAX_NESTING_DEPTH = 64
    private const val MAX_TOTAL_IOTAS = 4096

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val area = args.getArea(0, this.argc)
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val domain = AreaField.get(area.domainId)
            ?: throw MishapBadLocation(area.shape.center, "domain_expired")
        // 只能操作自己的领域
        if (domain.ownerId != caster.uuid) {
            throw MishapBadLocation(domain.shape.center, "not_your_domain")
        }
        val list = args.getList(1, this.argc)
        validateSpellList(list, args[1], 0, intArrayOf(0))
        val spells = list.toList()
        return SpellAction.Result(Spell(domain.id, caster.uuid, spells), 0, emptyList())
    }

    private fun validateSpellList(list: SpellList, perpetrator: Iota, depth: Int, count: IntArray) {
        if (depth > MAX_NESTING_DEPTH) {
            throw MishapInvalidIota.ofType(perpetrator, 0, "list")
        }
        for (iota in list) {
            if (++count[0] > MAX_TOTAL_IOTAS) {
                throw MishapInvalidIota.ofType(perpetrator, 0, "list")
            }
            if (iota is ListIota) {
                validateSpellList(iota.list, perpetrator, depth + 1, count)
            }
        }
    }

    private data class Spell(val id: UUID, val ownerId: UUID, val spells: List<Iota>) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (AreaField.setSpells(this.id, this.spells, this.ownerId)) {
                AreaField.setActive(this.id, true, this.ownerId)
            }
        }
    }
}
