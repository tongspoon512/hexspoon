package ram.talia.moreiotas.common.casting.actions.matrices

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import org.ejml.simple.SimpleMatrix
import ram.talia.moreiotas.api.asActionResult
import ram.talia.moreiotas.api.asSimpleMatrix
import ram.talia.moreiotas.api.mod.MoreIotasConfig

/**
 * 从数字 / 向量 / 列表构造矩阵。
 */
object OpMakeMatrix : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        when (val arg = args[0]) {
            is DoubleIota -> return SimpleMatrix(1, 1, false, arg.double).asActionResult
            is Vec3Iota -> return arg.vec3.asSimpleMatrix.asActionResult
            is ListIota -> {
                val list = arg.list
                // 空列表无法构成有效矩阵，统一要求行列均为正数
                if (!list.nonEmpty)
                    throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")

                val numRows = when (val car = list.car) {
                    is DoubleIota -> 1
                    is Vec3Iota -> 3
                    is ListIota -> car.list.size()
                    else -> throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                }
                val numCols = list.size()
                if (numRows <= 0 || numCols <= 0)
                    throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")

                val maxSize = MoreIotasConfig.maxMatrixSize
                if (numRows > maxSize || numCols > maxSize)
                    throw MishapInvalidIota.of(arg, 0, "matrix.max_size", maxSize, numRows, numCols)

                val matrix = SimpleMatrix(numRows, numCols)

                list.forEachIndexed { col, iota ->
                    when (iota) {
                        is DoubleIota -> {
                            if (numRows != 1) throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                            matrix.set(0, col, iota.double)
                        }
                        is Vec3Iota -> {
                            if (numRows != 3) throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                            val vec = iota.vec3
                            matrix.set(0, col, vec.x)
                            matrix.set(1, col, vec.y)
                            matrix.set(2, col, vec.z)
                        }
                        is ListIota -> {
                            if (numRows != iota.list.size()) throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                            iota.list.forEachIndexed { row, innerIota ->
                                if (innerIota !is DoubleIota) throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                                matrix.set(row, col, innerIota.double)
                            }
                        }
                        // 混合类型的列表必须报错，而不是静默留下 0
                        else -> throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
                    }
                }

                return matrix.asActionResult
            }
            else -> throw MishapInvalidIota.ofType(arg, 0, "possible_matrix")
        }
    }
}
