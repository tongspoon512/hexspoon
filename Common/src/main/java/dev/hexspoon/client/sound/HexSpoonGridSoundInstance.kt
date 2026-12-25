package dev.hexspoon.client.sound

import at.petrak.hexcasting.common.lib.HexSounds
import dev.hexspoon.client.gui.HexSpoonSpellcastingScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Mth
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3

/**
 * 施法网格的环境音实例。
 *
 * 替代 HexCasting 的 GridSoundInstance：后者只在 GuiSpellcasting 打开时保持环境音并跟随鼠标，
 * 且坐标字段为 protected，原实现依赖 MixinAbstractSoundInstance + MixinGridSoundInstance 注入。
 * 本类直接继承 AbstractTickableSoundInstance，在子类内写入 protected 坐标，无需 Mixin。
 */
class HexSpoonGridSoundInstance(val player: Player) : AbstractTickableSoundInstance(
    HexSounds.CASTING_AMBIANCE,
    SoundSource.PLAYERS,
    SoundInstance.createUnseededRandom()
) {
    var mousePosX: Double = 0.5
    var mousePosY: Double = 0.5

    init {
        val lookVec = player.lookAngle
        val playerPos = player.eyePosition
        this.x = playerPos.x + lookVec.x
        this.y = playerPos.y + lookVec.y
        this.z = playerPos.z + lookVec.z
        this.attenuation = SoundInstance.Attenuation.LINEAR
        this.looping = true
        this.delay = 0
        this.relative = false
    }

    override fun tick() {
        val screen = Minecraft.getInstance().screen
        if (screen !is HexSpoonSpellcastingScreen) {
            stop()
            return
        }

        val horizontalPlanarVector = calculateVectorFromPitchAndYaw(player.xRot + 90, player.yRot)
        val verticalPlanarVector = calculateVectorFromPitchAndYaw(player.xRot, player.yRot + 90)
        val normalVector = calculateVectorFromPitchAndYaw(player.xRot, player.yRot)
        val newPos = player.eyePosition
            .add(normalVector)
            .add(horizontalPlanarVector.scale(PAN_SCALE * 2 * (mousePosX - 0.5)))
            .add(verticalPlanarVector.scale(PAN_SCALE * 2 * (mousePosY - 0.5)))
        this.x = newPos.x
        this.y = newPos.y
        this.z = newPos.z
    }

    private fun calculateVectorFromPitchAndYaw(pitch: Float, yaw: Float): Vec3 {
        val radiansPitch = pitch * Mth.DEG_TO_RAD
        val radiansYaw = -yaw * Mth.DEG_TO_RAD
        val xComponent = Mth.cos(radiansYaw.toDouble()).toDouble()
        val zComponent = Mth.sin(radiansYaw.toDouble()).toDouble()
        val azimuthHorizontal = Mth.cos(radiansPitch.toDouble()).toDouble()
        val azimuthVertical = Mth.sin(radiansPitch.toDouble()).toDouble()
        return Vec3(zComponent * azimuthHorizontal, -azimuthVertical, xComponent * azimuthHorizontal)
    }

    companion object {
        private const val PAN_SCALE = 0.5
    }
}
