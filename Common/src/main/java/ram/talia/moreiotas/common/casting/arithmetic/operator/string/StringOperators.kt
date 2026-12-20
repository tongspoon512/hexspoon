package ram.talia.moreiotas.common.casting.arithmetic.operator.string

import at.petrak.hexcasting.api.casting.asActionResult
import at.petrak.hexcasting.api.casting.arithmetic.operator.OperatorBasic
import at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaMultiPredicate
import at.petrak.hexcasting.api.casting.arithmetic.predicates.IotaPredicate
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.common.casting.arithmetic.operator.nextPositiveIntUnderInclusive
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes.DOUBLE
import ram.talia.moreiotas.api.asActionResult
import ram.talia.moreiotas.api.casting.iota.StringIota
import ram.talia.moreiotas.api.mod.MoreIotasConfig
import ram.talia.moreiotas.common.casting.arithmetic.operator.nextString
import ram.talia.moreiotas.common.lib.hex.MoreIotasIotaTypes.STRING
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object OperatorStringMul : OperatorBasic(
    2, IotaMultiPredicate.either(
        IotaMultiPredicate.pair(IotaPredicate.ofType(STRING), IotaPredicate.ofType(DOUBLE)),
        IotaMultiPredicate.pair(IotaPredicate.ofType(DOUBLE), IotaPredicate.ofType(STRING))
    )
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator()
        val first = it.next()
        val second = it.next()

        val countIota: DoubleIota
        val countIdx: Int
        val num: Int
        val str: String
        if (first is DoubleIota) {
            countIota = first
            countIdx = 1
            num = toRepeatCount(first, countIdx)
            str = (second as StringIota).string
        } else {
            countIota = second as DoubleIota
            countIdx = 0
            num = toRepeatCount(countIota, countIdx)
            str = (first as StringIota).string
        }

        // 空串无论重复多少次都是空串，先单独处理避免无谓的大容量分配
        if (str.isEmpty()) {
            return "".asActionResult
        }
        val max = MoreIotasConfig.maxStringLength
        val total = num.toLong() * str.length
        if (total > max) {
            throw MishapInvalidIota.of(countIota, countIdx, "string.max_size", max, total)
        }
        return str.repeat(num).asActionResult
    }

    private fun toRepeatCount(iota: DoubleIota, reverseIdx: Int): Int {
        val double = iota.double
        if (!double.isFinite()) {
            throw MishapInvalidIota.of(iota, reverseIdx, "int")
        }
        val rounded = double.roundToInt()
        if (abs(double - rounded) > DoubleIota.TOLERANCE) {
            throw MishapInvalidIota.of(iota, reverseIdx, "int")
        }
        if (rounded < 0) {
            throw MishapInvalidIota.of(iota, reverseIdx, "int.positive")
        }
        return rounded
    }
}

object OperatorStringIndex : OperatorBasic(
    2, IotaMultiPredicate.pair(IotaPredicate.ofType(STRING), IotaPredicate.ofType(DOUBLE))
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator()
        val str = (it.next() as StringIota).string
        val indexIota = it.next() as DoubleIota
        val double = indexIota.double
        if (!double.isFinite()) {
            throw MishapInvalidIota.of(indexIota, 0, "int")
        }
        val index = double.roundToInt()
        if (abs(double - index) > DoubleIota.TOLERANCE) {
            throw MishapInvalidIota.of(indexIota, 0, "int")
        }
        return str.getOrNull(index)?.toString()?.asActionResult ?: listOf(NullIota())
    }
}

object OperatorStringSlice : OperatorBasic(
    3, IotaMultiPredicate.triple(
        IotaPredicate.ofType(STRING),
        IotaPredicate.ofType(DOUBLE),
        IotaPredicate.ofType(DOUBLE)
    )
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator().withIndex()
        val str = it.nextString(arity)
        val index0 = it.nextPositiveIntUnderInclusive(str.length, arity)
        val index1 = it.nextPositiveIntUnderInclusive(str.length, arity)

        if (index0 == index1) {
            return "".asActionResult
        }
        return str.substring(min(index0, index1), max(index0, index1)).asActionResult
    }
}

object OperatorStringIndexOf : OperatorBasic(
    2, IotaMultiPredicate.pair(IotaPredicate.ofType(STRING), IotaPredicate.ofType(STRING))
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator().withIndex()
        val toSearch = it.nextString(arity)
        val searchFor = it.nextString(arity)
        return toSearch.indexOf(searchFor).asActionResult
    }
}

object OperatorStringRemove : OperatorBasic(
    2, IotaMultiPredicate.pair(
        IotaPredicate.ofType(STRING),
        IotaPredicate.or(IotaPredicate.ofType(STRING), IotaPredicate.ofType(DOUBLE))
    )
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator().withIndex()
        val removeFrom = it.nextString(arity)

        val (_, x) = it.next()
        return if (x is StringIota) {
            // 使用字面量查找而不是 replaceFirst，避免把字符串当成正则表达式
            val needle = x.string
            if (needle.isEmpty()) {
                removeFrom
            } else {
                val idx = removeFrom.indexOf(needle)
                if (idx < 0) removeFrom else removeFrom.substring(0, idx) + removeFrom.substring(idx + needle.length)
            }
        } else {
            val double = (x as DoubleIota).double
            val rounded = double.roundToInt()
            if (!double.isFinite() || abs(double - rounded) > DoubleIota.TOLERANCE || rounded !in 0..removeFrom.length) {
                throw MishapInvalidIota.of(x, 0, "int.positive.less.equal", removeFrom.length)
            }
            if (rounded == removeFrom.length) {
                removeFrom
            } else {
                removeFrom.substring(0, rounded) + removeFrom.substring(rounded + 1)
            }
        }.asActionResult
    }
}

object OperatorStringReplace : OperatorBasic(
    3, IotaMultiPredicate.triple(
        IotaPredicate.ofType(STRING),
        IotaPredicate.or(IotaPredicate.ofType(DOUBLE), IotaPredicate.ofType(STRING)),
        IotaPredicate.ofType(STRING)
    )
) {
    override fun apply(iotas: Iterable<Iota>, env: CastingEnvironment): Iterable<Iota> {
        val it = iotas.iterator().withIndex()
        val replaceIn = it.nextString(arity)
        val (_, x) = it.next()
        val replaceWith = it.nextString()

        return if (x is StringIota) {
            // 使用字面量查找而不是 replaceFirst，避免正则表达式语义与非法分组引用
            val needle = x.string
            val idx = replaceIn.indexOf(needle)
            if (idx < 0) {
                replaceIn
            } else {
                replaceIn.substring(0, idx) + replaceWith + replaceIn.substring(idx + needle.length)
            }
        } else {
            val double = (x as DoubleIota).double
            val rounded = double.roundToInt()
            if (!double.isFinite() || abs(double - rounded) > DoubleIota.TOLERANCE || rounded !in 0..replaceIn.length) {
                throw MishapInvalidIota.of(x, 0, "int.positive.less.equal", replaceIn.length)
            }

            val replaceLength = min(replaceIn.length - rounded, replaceWith.length)
            replaceIn.substring(0, rounded) +
                replaceWith.substring(0, replaceLength) +
                replaceIn.substring(rounded + replaceLength)
        }.asActionResult
    }
}
