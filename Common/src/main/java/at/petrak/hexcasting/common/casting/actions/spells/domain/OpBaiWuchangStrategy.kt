package at.petrak.hexcasting.common.casting.actions.spells.domain

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import dev.hexspoon.api.casting.getArea
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * 白无常之策略：暂停或恢复领域的释放。
 */
object OpBaiWuchangStrategy : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val area = args.getArea(0, this.argc)
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val domain = AreaField.get(area.domainId)
            ?: throw MishapBadLocation(area.shape.center, "domain_expired")
        // 只能暂停/恢复自己的领域
        if (domain.ownerId != caster.uuid) {
            throw MishapBadLocation(domain.shape.center, "not_your_domain")
        }
        return SpellAction.Result(Spell(domain.id, caster.uuid, !domain.active), 0, emptyList())
    }

    private data class Spell(val id: UUID, val ownerId: UUID, val active: Boolean) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            AreaField.setActive(this.id, this.active, this.ownerId)
        }
    }
}
