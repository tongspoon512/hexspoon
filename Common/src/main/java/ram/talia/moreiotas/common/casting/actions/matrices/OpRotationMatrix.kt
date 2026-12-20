package ram.talia.moreiotas.common.casting.actions.matrices

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getDouble
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import org.ejml.simple.SimpleMatrix
import ram.talia.moreiotas.api.asActionResult
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 绕 [轴][axis] 旋转 [theta] 弧度的 3x3 旋转矩阵。
 */
object OpRotationMatrix : ConstMediaAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val axis = args.getVec3(0, argc)
        val theta = args.getDouble(1, argc)

        if (!theta.isFinite()) {
            throw MishapInvalidIota.of(args[1], 0, "double")
        }
        val lengthSq = axis.x * axis.x + axis.y * axis.y + axis.z * axis.z
        if (!lengthSq.isFinite()) {
            throw MishapInvalidIota.of(args[0], 0, "vec3")
        }
        // 零向量没有旋转轴，返回单位阵；其余情况先归一化，保证结果为纯旋转矩阵
        if (lengthSq < 1e-12) {
            return SimpleMatrix.identity(3).asActionResult
        }
        val invLen = 1.0 / sqrt(lengthSq)
        val x = axis.x * invLen
        val y = axis.y * invLen
        val z = axis.z * invLen
        val c = cos(theta)
        val s = sin(theta)
        val nc = 1 - c

        return SimpleMatrix(
            arrayOf(
                doubleArrayOf(c + x * x * nc, x * y * nc - z * s, x * z * nc + y * s),
                doubleArrayOf(y * x * nc + z * s, c + y * y * nc, y * z * nc - x * s),
                doubleArrayOf(z * x * nc - y * s, z * y * nc + x * s, c + z * z * nc)
            )
        ).asActionResult
    }
}
