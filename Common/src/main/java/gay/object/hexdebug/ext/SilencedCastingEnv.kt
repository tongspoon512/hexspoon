package gay.`object`.hexdebug.ext

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.PatternShapeMatch
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.MishapEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.pigment.FrozenPigment
import dev.hexspoon.api.HexSpoonConfig
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import java.util.function.Predicate

/**
 * Casting environment used by delayed spells so they do not spam chat every tick. Ported from
 * HexOverpowered; 26.1's {@link PlayerBasedCastEnv} constructor already supplies the world.
 *
 * 玩家环境保留 [PlayerBasedCastEnv] 子类语义；其它环境（法术环、领域等）使用通用代理，
 * 委托原环境的范围/权限/计费/扩展语义，仅静默普通输出并按配置转发 mishap。
 */
class SilencedCastingEnv private constructor(private val master: PlayerBasedCastEnv) :
    PlayerBasedCastEnv(master.caster, master.castingHand) {

    override fun extractMediaEnvironment(amount: Long, simulate: Boolean): Long =
        master.extractMedia(amount, simulate)

    override fun getCastingHand() = master.castingHand

    override fun getPigment() = master.pigment

    override fun printMessage(message: Component) {}

    override fun sendMishapMsgToPlayer(mishap: OperatorSideEffect.DoMishap) {
        if (HexSpoonConfig.server().showDelayedSpellErrors()) {
            super.sendMishapMsgToPlayer(mishap)
        }
    }

    companion object {
        @JvmStatic
        fun from(env: CastingEnvironment): CastingEnvironment {
            if (HexSpoonConfig.server().bypassesSilencedEnvRestrictions()) return env
            if (env is SilencedCastingEnv || env is GenericSilencedCastingEnv) return env
            if (env is PlayerBasedCastEnv) return SilencedCastingEnv(env)
            return GenericSilencedCastingEnv(env)
        }
    }
}

/**
 * 非玩家施法环境的最小通用静默代理：所有核心语义委托给原环境，只拦截普通消息输出。
 */
private class GenericSilencedCastingEnv(private val master: CastingEnvironment) :
    CastingEnvironment(master.world) {

    override fun getCastingEntity(): LivingEntity? = master.castingEntity

    override fun getMishapEnvironment(): MishapEnvironment = master.mishapEnvironment

    override fun mishapSprayPos(): Vec3 = master.mishapSprayPos()

    override fun getCastingHand(): InteractionHand = master.castingHand

    override fun getUsableStacks(mode: CastingEnvironment.StackDiscoveryMode): List<ItemStack> =
        master.getUsableStacks(mode)

    override fun getPrimaryStacks(): List<CastingEnvironment.HeldItemInfo> = master.primaryStacks

    override fun replaceItem(
        stackOk: Predicate<ItemStack>,
        replaceWith: ItemStack,
        hand: InteractionHand?,
    ): Boolean = master.replaceItem(stackOk, replaceWith, hand)

    override fun getPigment(): FrozenPigment = master.pigment

    override fun setPigment(pigment: FrozenPigment?): FrozenPigment? = master.setPigment(pigment)

    override fun produceParticles(particles: ParticleSpray, colorizer: FrozenPigment) =
        master.produceParticles(particles, colorizer)

    override fun printMessage(message: Component) {}

    // 直接委托原环境，保留其扩展、范围、权限与计费修正语义
    override fun precheckAction(match: PatternShapeMatch) = master.precheckAction(match)

    override fun extractMedia(cost: Long, simulate: Boolean): Long =
        master.extractMedia(cost, simulate)

    override fun isVecInRange(vec: Vec3): Boolean = master.isVecInRange(vec)

    override fun hasEditPermissionsAt(pos: BlockPos): Boolean = master.hasEditPermissionsAt(pos)

    override fun maxOpCount(): Int = master.maxOpCount()

    override fun maxStackSize(): Int = master.maxStackSize()

    override fun isEnlightened(): Boolean = master.isEnlightened()

    override fun postCast(image: CastingImage) = master.postCast(image)

    override fun postExecution(result: CastResult) {
        // 普通输出保持静默；仅当配置开启时把 mishap 错误消息转发给施法者/法术环
        if (!HexSpoonConfig.server().showDelayedSpellErrors()) return
        for (sideEffect in result.sideEffects) {
            if (sideEffect is OperatorSideEffect.DoMishap) {
                val msg = sideEffect.mishap.errorMessageWithName(this, sideEffect.errorCtx) ?: continue
                if (master is CircleCastEnv) {
                    master.impetus?.postPrint(msg)
                } else {
                    master.caster?.sendSystemMessage(msg)
                }
            }
        }
    }

    override fun extractMediaEnvironment(cost: Long, simulate: Boolean): Long =
        master.extractMedia(cost, simulate)

    override fun isVecInRangeEnvironment(vec: Vec3): Boolean = master.isVecInRange(vec)

    override fun hasEditPermissionsAtEnvironment(pos: BlockPos): Boolean =
        master.hasEditPermissionsAt(pos)
}
