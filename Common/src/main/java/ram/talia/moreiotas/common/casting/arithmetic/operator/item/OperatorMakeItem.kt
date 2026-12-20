package ram.talia.moreiotas.common.casting.arithmetic.operator.item

import at.petrak.hexcasting.api.casting.arithmetic.operator.OperatorBasic
import at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaMultiPredicate
import at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaPredicate
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes.DOUBLE
import net.minecraft.world.item.ItemStack
import ram.talia.moreiotas.api.asActionResult
import ram.talia.moreiotas.api.casting.iota.ItemStackIota
import ram.talia.moreiotas.api.casting.iota.ItemTypeIota
import ram.talia.moreiotas.common.casting.arithmetic.operator.nextPositiveInt
import ram.talia.moreiotas.common.lib.hex.MoreIotasIotaTypes.ITEM_STACK
import ram.talia.moreiotas.common.lib.hex.MoreIotasIotaTypes.ITEM_TYPE

object OperatorMakeItem : OperatorBasic(
    2, IotaMultiPredicate.pair(
        IotaPredicate.any(IotaPredicate.ofType(ITEM_TYPE), IotaPredicate.ofType(ITEM_STACK)),
        IotaPredicate.ofType(DOUBLE)
    )
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator().withIndex()
        val (_, typeOrStack) = it.next()
        val count = it.nextPositiveInt(arity)

        val maxCount = when (typeOrStack) {
            is ItemTypeIota -> ItemStack(typeOrStack.item).maxStackSize
            is ItemStackIota -> typeOrStack.itemStack.maxStackSize
            else -> error("iota argument to OperatorMakeItem must be one of ItemType or ItemStack.")
        }
        // 数量不能超过物品自身堆叠上限，也不能为 0
        if (count < 1 || count > maxCount) {
            throw MishapInvalidIota.of(DoubleIota(count.toDouble()), 0, "int.positive.less.equal", maxCount)
        }

        return when (typeOrStack) {
            is ItemTypeIota -> ItemStack(typeOrStack.item, count).asActionResult
            is ItemStackIota -> typeOrStack.itemStack.copyWithCount(count).asActionResult
            else -> error("iota argument to OperatorMakeItem must be one of ItemType or ItemStack.")
        }
    }
}
