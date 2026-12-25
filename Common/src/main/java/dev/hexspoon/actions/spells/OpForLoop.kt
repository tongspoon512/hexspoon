package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.getPositiveIntUnderInclusive
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds

/**
 * 佛尔循环之策略：出栈列表 iota（栈顶）、数字 iota（次数，次顶）与任意其他 iota（再次之）。
 * 以该任意 iota 置于栈顶作为起始栈，把列表 iota 中的代码连续执行指定次数。
 * 参考托特之策略（OpForEach）：通过 continuation 上的 FrameEvaluate 链驱动执行，
 * 但不在轮次间重置栈、也不把结果收集成列表，而是让栈自然延续。
 */
object OpForLoop : Action {
    /** 单次最多执行轮数，防止过大次数卡死服务器；负数和越界值触发参数事故。 */
    const val MAX_ITERATIONS = 4096

    override fun operate(
        env: CastingEnvironment,
        image: CastingImage,
        continuation: SpellContinuation
    ): OperationResult {
        val stack = image.stack.toMutableList()
        if (stack.size < 3)
            throw MishapNotEnoughArgs(3, stack.size)

        val top = stack.lastIndex
        val code = stack.getList(top, stack.size)
        val iterations = stack.getPositiveIntUnderInclusive(top - 1, MAX_ITERATIONS, stack.size)
        val datum: Iota = stack[top - 2]

        stack.removeAt(top)
        stack.removeAt(top - 1)
        stack.removeAt(top - 2)
        // 以任意 iota 作为栈起始（栈顶）
        stack.add(datum)

        // SpellContinuation 后入先出：依次压入 iterations 个执行帧即可顺序执行对应轮数。
        // 次数为 0 时不压入任何执行帧，初始栈保持不变。
        var nextContinuation = continuation
        repeat(iterations) {
            nextContinuation = nextContinuation.pushFrame(FrameEvaluate(code, true))
        }

        return OperationResult(
            image.withUsedOp().copy(stack = stack),
            listOf(),
            nextContinuation,
            HexEvalSounds.THOTH
        )
    }
}
