package pub.pigeon.yggdyy.hexcreating.cast

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getInt
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import com.simibubi.create.AllBlocks
import com.simibubi.create.content.equipment.armor.BacktankBlockEntity
import com.simibubi.create.content.kinetics.base.KineticBlockEntity
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity.FuelType
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import pub.pigeon.yggdyy.hexcreating.HexCreatingCompat
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlocks
import pub.pigeon.yggdyy.hexcreating.blocks.train_gate.TrainGateCoreBlockEntity
import java.util.function.BiConsumer
import kotlin.math.abs
import kotlin.math.min
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import dev.hexspoon.actions.mishaps.MishapLogistics
import dev.hexspoon.logistics.LogisticsBindingStore
import java.util.UUID

/**
 * All HexCreating patterns. Ported from upstream; only the Create API package and the
 * 26.1 iota API have been adapted. Protected Blaze Burner fields are reached through
 * a tiny reflection helper instead of a mixin.
 */
object HexCreatingActions {
    private val ACTIONS = LinkedHashMap<Identifier, ActionRegistryEntry>()

    fun register(r: BiConsumer<ActionRegistryEntry, Identifier>) {
        ACTIONS.forEach { (id, entry) -> r.accept(entry, id) }
    }

    init {
        add("kelvin_heat_gambit", "qadedadd", HexDir.SOUTH_WEST, OpKelvinHeatGambit())
        add("kelvin_super_heat_gambit", "qadedade", HexDir.SOUTH_WEST, OpKelvinSuperHeatGambit())
        add("kelvin_time_purification", "qadedadw", HexDir.SOUTH_WEST, OpKelvinTimePurification())
        add("kelvin_type_purification", "qadedadq", HexDir.SOUTH_WEST, OpKelvinTypePurification())
        add("pascal_time_purification", "qadedaed", HexDir.SOUTH_WEST, OpPascalTimePurification())
        add("kinetic_rotation_purification", "qadedaqd", HexDir.SOUTH_WEST, OpKineticRotationPurification())
        add("kinetic_network_stress_all_purification", "qadedaqe", HexDir.SOUTH_WEST,
            OpKineticNetworkStressAllPurification())
        add("kinetic_network_stress_used_purification", "qadedaqw", HexDir.SOUTH_WEST,
            OpKineticNetworkStressUsedPurification())
        add("kinetic_stress_purification", "qadedaqq", HexDir.SOUTH_WEST, OpKineticStressPurification())
        add("train_gate_set_up_gambit", "aadqwqwqwqwqwqqqaq", HexDir.SOUTH_WEST, OpTrainGateSetUpGambit())
        add("tune_frequency", "weqwwqaeeeaqwwqewae", HexDir.EAST, OpTuneFrequency())
        add("dispatch", "eeqawqwqwedwwewweww", HexDir.SOUTH_EAST, OpDispatch())
    }

    private fun add(name: String, stroke: String, dir: HexDir, action: Action) {
        ACTIONS[HexCreatingCompat.id(name)] =
            ActionRegistryEntry(HexPattern.fromAngles(stroke, dir), action)
    }
}

// 校验并读取正数 tick，拒绝负数/零，避免 abs(Int.MIN_VALUE) 仍为负与无意义扣费。
private fun positiveTick(args: List<Iota>): Int {
    val raw = args.getInt(1, 2)
    if (raw <= 0) {
        throw MishapInvalidIota.of(args[1], 0, "int.positive")
    }
    return raw
}

// 把 tick 转为 media 消耗（dust 单位），使用 Long 计算避免 Int 溢出。
private fun tickCost(tick: Int): Long =
    MediaConstants.DUST_UNIT * tick.toLong() / 20L

private fun blazeBurnerAt(env: CastingEnvironment, pos: BlockPos): BlazeBurnerBlockEntity? {
    if (!env.world.getBlockState(pos).`is`(AllBlocks.BLAZE_BURNER)) {
        return null
    }
    return env.world.getBlockEntity(pos) as? BlazeBurnerBlockEntity
}

private fun field(entity: Any, name: String): java.lang.reflect.Field =
    entity.javaClass.getDeclaredField(name).apply { isAccessible = true }

private fun getRemainingBurnTime(e: BlazeBurnerBlockEntity): Int =
    field(e, "remainingBurnTime").getInt(e)

private fun setRemainingBurnTime(e: BlazeBurnerBlockEntity, value: Int) {
    field(e, "remainingBurnTime").setInt(e, value)
}

private fun getActiveFuel(e: BlazeBurnerBlockEntity): FuelType =
    field(e, "activeFuel").get(e) as FuelType

private fun setActiveFuel(e: BlazeBurnerBlockEntity, fuel: FuelType) {
    field(e, "activeFuel").set(e, fuel)
}

class OpKelvinHeatGambit : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val tick = positiveTick(args)
        val burner = blazeBurnerAt(env, pos)
            ?: throw MishapBadBlock(pos, Component.translatable("mishaps.need_blaze_burner"))
        val heat = BlazeBurnerBlock.getHeatLevelOf(env.world.getBlockState(pos))
        // SMOULDERING 才是未点燃状态；FADING 仍在燃烧，允许补充。SEETHING 下无法改为普通燃烧，直接拒绝避免无效扣费。
        if (heat == BlazeBurnerBlock.HeatLevel.NONE || heat == BlazeBurnerBlock.HeatLevel.SMOULDERING
            || heat == BlazeBurnerBlock.HeatLevel.SEETHING) {
            throw MishapBadBlock(pos, Component.translatable("mishaps.need_blaze_burner_with_blaze"))
        }
        return SpellAction.Result(Spell(pos, tick), tickCost(tick), listOf())
    }

    private data class Spell(val targetPos: BlockPos, val targetTick: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (targetTick <= 0) return
            val e = env.world.getBlockEntity(targetPos) as? BlazeBurnerBlockEntity ?: return
            if (e.isCreative || getActiveFuel(e) == FuelType.SPECIAL) return
            setActiveFuel(e, FuelType.NORMAL)
            val total = getRemainingBurnTime(e).coerceAtLeast(0).toLong() + targetTick.toLong()
            setRemainingBurnTime(e, min(BlazeBurnerBlockEntity.MAX_HEAT_CAPACITY.toLong(), total).toInt())
            e.updateBlockState()
        }
    }
}

class OpKelvinSuperHeatGambit : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val tick = positiveTick(args)
        blazeBurnerAt(env, pos)
            ?: throw MishapBadBlock(pos, Component.translatable("mishaps.need_blaze_burner"))
        val heat = BlazeBurnerBlock.getHeatLevelOf(env.world.getBlockState(pos))
        // 仅拒绝未点燃（NONE/SMOULDERING）；FADING 仍在燃烧，允许延长/升为过热。
        if (heat == BlazeBurnerBlock.HeatLevel.NONE || heat == BlazeBurnerBlock.HeatLevel.SMOULDERING) {
            throw MishapBadBlock(pos, Component.translatable("mishaps.need_blaze_burner_with_blaze"))
        }
        return SpellAction.Result(Spell(pos, tick), tickCost(tick), listOf())
    }

    private data class Spell(val targetPos: BlockPos, val targetTick: Int) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (targetTick <= 0) return
            val e = env.world.getBlockEntity(targetPos) as? BlazeBurnerBlockEntity ?: return
            if (e.isCreative) return
            // 无论原燃料类型，都把已有剩余燃烧时间与新时长相加后再封顶，避免丢失原有时间。
            val total = getRemainingBurnTime(e).coerceAtLeast(0).toLong() + targetTick.toLong()
            setActiveFuel(e, FuelType.SPECIAL)
            setRemainingBurnTime(e, min(BlazeBurnerBlockEntity.MAX_HEAT_CAPACITY.toLong(), total).toInt())
            e.updateBlockState()
        }
    }
}

class OpKelvinTimePurification : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertVecInRange(Vec3.atCenterOf(pos))
        val e = blazeBurnerAt(env, pos) ?: return listOf(NullIota())
        return listOf(DoubleIota(getRemainingBurnTime(e) * 1.0))
    }
}

class OpKelvinTypePurification : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertVecInRange(Vec3.atCenterOf(pos))
        val e = blazeBurnerAt(env, pos) ?: return listOf(NullIota())
        return listOf(DoubleIota(when (getActiveFuel(e)) {
            FuelType.SPECIAL -> 2.0
            FuelType.NORMAL -> 1.0
            else -> 0.0
        }))
    }
}

class OpPascalTimePurification : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertVecInRange(Vec3.atCenterOf(pos))
        val state = env.world.getBlockState(pos)
        if (!state.`is`(AllBlocks.COPPER_BACKTANK) && !state.`is`(AllBlocks.NETHERITE_BACKTANK)) {
            return listOf(NullIota())
        }
        val e = env.world.getBlockEntity(pos) as? BacktankBlockEntity ?: return listOf(NullIota())
        return listOf(DoubleIota(e.airLevel * 1.0))
    }
}

open class OpKineticBasePurification : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertVecInRange(Vec3.atCenterOf(pos))
        env.world.getBlockEntity(pos) as? KineticBlockEntity ?: return listOf(NullIota())
        return run(pos, env)
    }

    open fun run(targetPos: BlockPos, env: CastingEnvironment): List<Iota> = listOf()
}

class OpKineticRotationPurification : OpKineticBasePurification() {
    override fun run(targetPos: BlockPos, env: CastingEnvironment): List<Iota> {
        val e = env.world.getBlockEntity(targetPos) as KineticBlockEntity
        return listOf(DoubleIota(abs(e.speed * 1.0)))
    }
}

class OpKineticNetworkStressAllPurification : OpKineticBasePurification() {
    override fun run(targetPos: BlockPos, env: CastingEnvironment): List<Iota> {
        val e = env.world.getBlockEntity(targetPos) as KineticBlockEntity
        val network = e.orCreateNetwork ?: return listOf(DoubleIota(0.0))
        return listOf(DoubleIota(network.calculateCapacity() * 1.0))
    }
}

class OpKineticNetworkStressUsedPurification : OpKineticBasePurification() {
    override fun run(targetPos: BlockPos, env: CastingEnvironment): List<Iota> {
        val e = env.world.getBlockEntity(targetPos) as KineticBlockEntity
        val network = e.orCreateNetwork ?: return listOf(DoubleIota(0.0))
        return listOf(DoubleIota(network.calculateStress() * 1.0))
    }
}

class OpKineticStressPurification : OpKineticBasePurification() {
    override fun run(targetPos: BlockPos, env: CastingEnvironment): List<Iota> {
        val e = env.world.getBlockEntity(targetPos) as KineticBlockEntity
        return listOf(DoubleIota(
            (e.calculateAddedStressCapacity() - e.calculateStressApplied()) * 1.0 * abs(e.speed)))
    }
}

class OpTrainGateSetUpGambit : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos1 = args.getBlockPos(0, argc)
        val pos2 = args.getBlockPos(1, argc)
        env.assertPosInRangeForEditing(pos1)
        env.assertPosInRangeForEditing(pos2)
        if (!env.world.getBlockState(pos1).`is`(HexCreatingBlocks.TRAIN_GATE_CORE)) {
            throw MishapBadBlock(pos1, Component.translatable("mishaps.need_train_gate_core"))
        }
        if (!env.world.getBlockState(pos2).`is`(HexCreatingBlocks.TRAIN_GATE_CORE)) {
            throw MishapBadBlock(pos2, Component.translatable("mishaps.need_train_gate_core"))
        }
        val distance = (abs(pos1.x - pos2.x) + abs(pos1.y - pos2.y) + abs(pos1.z - pos2.z)).toLong()
        return SpellAction.Result(Spell(pos1, pos2), MediaConstants.DUST_UNIT / 10L * distance, listOf())
    }

    private data class Spell(val pos1: BlockPos, val pos2: BlockPos) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val world = env.world
            val core1 = world.getBlockEntity(pos1) as? TrainGateCoreBlockEntity ?: return
            val core2 = world.getBlockEntity(pos2) as? TrainGateCoreBlockEntity ?: return
            core1.tryDestroyGate()
            core2.tryDestroyGate()
            if (core1.canSetUpGate() && core2.canSetUpGate()) {
                core1.setUpGate(pos2)
                core2.setUpGate(pos1)
            }
        }
    }
}


/**
 * 调频：出栈一个向量（方块坐标），把玩家绑定到该方块所属的 Create 物流网络。消耗 10 紫水晶粉。
 */
class OpTuneFrequency : SpellAction {
    override val argc = 1
    private val MEDIA_COST = 10L * MediaConstants.DUST_UNIT

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val networkId = LogisticsCompat.getNetworkId(env.world, pos)
            ?: throw MishapBadBlock(pos, Component.translatable("mishaps.need_logistics_link"))
        return SpellAction.Result(
            Spell(caster, networkId, pos),
            MEDIA_COST,
            listOf(ParticleSpray.burst(Vec3.atCenterOf(pos), 0.6, 8)),
        )
    }

    private data class Spell(
        val caster: ServerPlayer,
        val networkId: UUID,
        val pos: BlockPos,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            LogisticsBindingStore.setNetworkId(caster, networkId)
            caster.sendOverlayMessage(
                Component.translatable("hexcreating.message.tuned", networkId.toString().take(8)),
            )
        }
    }
}

/**
 * 发报：无输入，消耗 0.25 紫水晶粉，打开绑定物流网络的自建发报机界面。
 */
class OpDispatch : SpellAction {
    override val argc = 0
    private val MEDIA_COST = MediaConstants.DUST_UNIT / 4L

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
        val networkId = LogisticsBindingStore.get(caster).networkId()
            ?: throw MishapLogistics("hexcreating.mishap.not_tuned")
        if (!LogisticsCompat.mayInteract(networkId, caster)) {
            throw MishapLogistics("hexcreating.mishap.locked")
        }
        return SpellAction.Result(
            Spell(caster, networkId),
            MEDIA_COST,
            listOf(ParticleSpray.burst(caster.position().add(0.0, 1.0, 0.0), 0.6, 8)),
        )
    }

    private data class Spell(
        val caster: ServerPlayer,
        val networkId: UUID,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            LogisticsCompat.open(caster, networkId)
        }
    }
}
