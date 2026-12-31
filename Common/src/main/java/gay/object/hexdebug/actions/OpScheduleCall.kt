package gay.`object`.hexdebug.actions

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.SpellList
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getInt
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell
import at.petrak.hexcasting.api.casting.mishaps.MishapEvalTooMuch
import at.petrak.hexcasting.api.casting.mishaps.MishapInternalException
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import dev.hexspoon.api.HexSpoonConfig
import gay.`object`.hexdebug.HexDebug
import gay.`object`.hexdebug.ext.SilencedCastingEnv
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val USELESS_CALL_THRESHOLD = 10
private const val MAX_CALL_THRESHOLD = 100000

/**
 * Schedules a spell to run on a later tick, ported from HexOverpowered's {@code mind_env/schedule}.
 */
object OpScheduleCall : ConstMediaAction {

    private class SameTickCallCounter(private val limit: Int) {
        private var lastChangeAge = -1
        private var calledCount = 0

        fun update(now: Int) {
            if (now == lastChangeAge) {
                calledCount++
                if (calledCount >= limit) {
                    calledCount = 0
                    throw MishapEvalTooMuch()
                }
            } else {
                calledCount = 1
            }
            lastChangeAge = now
        }
    }

    /** 任务池不再持有键的强引用，键统一由外部 UUID 映射管理，避免 WeakHashMap 无法回收。 */
    private class TaskPool {
        val queue = ArrayDeque<Task>()

        fun cancel(): Boolean {
            val ret = queue.any { !it.executed }
            queue.clear()
            return ret
        }

        fun execute(tick: Int) {
            val peek = queue.peekFirst() ?: return
            if (peek.execute(tick)) {
                val newPeek = queue.peekFirst()
                if (peek === newPeek) queue.pollFirst()
            }
        }

        val counterNormal = SameTickCallCounter(MAX_CALL_THRESHOLD)
        val counterDumb = SameTickCallCounter(USELESS_CALL_THRESHOLD)
    }

    private class Task(
        val myAge: Int,
        val env: CastingEnvironment,
        val code: SpellList,
        val action: (now: Int) -> Unit,
    ) {
        var executed = false

        fun execute(tick: Int): Boolean {
            if (tick < myAge) return false
            try {
                action(tick)
            } catch (e: StackOverflowError) {
                // A deferred spell must never let an Error escape into the server tick loop.
                report(env, MishapEvalTooMuch())
            } catch (e: Exception) {
                report(env, MishapInternalException(e))
            }
            executed = true
            return true
        }
    }

    /** 使用 UUID 作键：玩家用自身 UUID，法术环按维度与核心位置派生稳定 UUID。 */
    private val TaskMap = ConcurrentHashMap<UUID, TaskPool>()

    // 26.1 no longer exposes the current CastingImage to execute(), so remember it per thread in operate().
    private val currentImage = ThreadLocal<CastingImage?>()

    override val argc = 2

    override fun operate(
        env: CastingEnvironment,
        image: CastingImage,
        continuation: SpellContinuation,
    ): OperationResult {
        currentImage.set(image)
        try {
            return super.operate(env, image, continuation)
        } finally {
            currentImage.remove()
        }
    }

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        if (!HexSpoonConfig.server().enablesMindEnvActions()) {
            throw MishapDisallowedSpell("disallowed", HexDebug.id("mind_env/schedule"))
        }

        val tickThisExec = env.world.server.tickCount
        val key = pickKeyFrom(env)
            ?: throw MishapInternalException(IllegalStateException("no caster or circle key"))
        val code = args[0].let { topIota ->
            if (topIota is ListIota) topIota.list
            else if (topIota.executable()) SpellList.LList(listOf(topIota))
            else throw MishapInvalidIota.of(topIota, 0, "evaluatable")
        }
        val delay = args.getInt(1)
        val ravenDataATM = currentImage.get()?.userData?.getCompound(HexAPI.RAVENMIND_USERDATA)?.orElse(null)
        val taskPool = TaskMap.computeIfAbsent(key) { TaskPool() }

        val action: (Int) -> Unit = { tick ->
            taskPool.counterNormal.update(tick)
            val vm = CastingVM.empty(SilencedCastingEnv.from(env))
            ravenDataATM?.let { vm.image.userData.put(HexAPI.RAVENMIND_USERDATA, it) }
            vm.queueExecuteAndWrapIotas(code.toList(), env.world)
        }

        // A newly scheduled call replaces whatever was pending for this caster.
        if (taskPool.cancel()) taskPool.counterDumb.update(tickThisExec)

        if (delay <= 0) {
            try {
                action.invoke(tickThisExec)
            } catch (e: StackOverflowError) {
                throw MishapEvalTooMuch()
            } catch (e: Exception) {
                // Keep the immediate path consistent with Task.execute so a buggy spell can never
                // throw out of the server tick loop.
                report(env, MishapInternalException(e))
            }
            // 立即执行后池为空，及时移除映射，避免残留空池
            if (taskPool.queue.isEmpty()) TaskMap.remove(key, taskPool)
            return listOf()
        }

        taskPool.queue.addLast(Task(delay + tickThisExec, env, code, action))
        // 只有真正被推迟（delay > 0）的思维挂账才产生理智消耗；仅限玩家直接施法环境
        if (env is at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv) {
            env.getCaster()?.let { dev.hexspoon.sanity.SanityManager.onMindEnvSchedule(it) }
        }
        return listOf()
    }

    private fun pickKeyFrom(env: CastingEnvironment): UUID? {
        if (env is CircleCastEnv) {
            // 法术环没有玩家 UUID 时按维度 + 核心位置派生稳定 UUID，保证同一法术环共享任务池
            val pos = env.circleState().impetusPos
            val dim = env.world.dimension().toString()
            return UUID.nameUUIDFromBytes("hexdebug:circle:$dim:$pos".toByteArray(Charsets.UTF_8))
        }
        return env.caster?.uuid ?: env.castingEntity?.uuid
    }

    /**
     * Reports a delayed-spell mishap to the caster, unless the user turned
     * "show delayed spell errors" off in the config.
     */
    private fun report(env: CastingEnvironment, mishap: Mishap) {
        if (!HexSpoonConfig.server().showDelayedSpellErrors()) return
        val msg = mishap.errorMessageWithName(env, Mishap.Context(null, null)) ?: return
        if (env is CircleCastEnv) {
            env.impetus?.postPrint(msg)
        } else {
            env.caster?.sendSystemMessage(msg)
        }
    }

    @JvmStatic
    fun ProcessQueue(server: MinecraftServer) {
        // Snapshot the pools: a scheduled spell may schedule more work (or clear its own pool) while
        // this loop is running.
        for ((key, pool) in TaskMap.entries.toList()) {
            pool.execute(server.tickCount)
            // 空池移除，防止长期运行积累空映射
            if (pool.queue.isEmpty()) TaskMap.remove(key, pool)
        }
    }

    @JvmStatic
    fun ResetQueue(server: MinecraftServer) {
        TaskMap.clear()
    }

    /**
     * Drops every pending task owned by (or casting as) the given player. Called when the player
     * disconnects so deferred spells never run against an offline caster.
     */
    @JvmStatic
    fun forgetPlayer(player: ServerPlayer) {
        TaskMap.remove(player.uuid)
        TaskMap.entries.removeIf { (_, pool) -> pool.queue.any { it.env.caster?.uuid == player.uuid } }
    }

    fun QueryScheduledCode(env: CastingEnvironment): SpellList? {
        val key = pickKeyFrom(env) ?: return null
        val pool = TaskMap[key]
        return pool?.queue?.peekFirst()?.code
    }
}
