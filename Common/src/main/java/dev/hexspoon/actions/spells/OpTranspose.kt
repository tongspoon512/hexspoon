package dev.hexspoon.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.area.AreaKind
import at.petrak.hexcasting.api.casting.area.AreaShape
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import dev.hexspoon.api.casting.getArea
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.ProblemReporter
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Relative
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.ceil
import kotlin.math.floor

/**
 * 移形换位：交换两个长/宽/高一致的地之领域内的方块与实体（包括玩家）。
 *
 * 基础消耗 4 紫水晶粉，体积每超出 1 格额外增加 0.1 紫水晶粉；任一领域内存在玩家时额外增加 10 紫水晶粉。
 */
object OpTranspose : SpellAction {
    override val argc = 2

    /** 单次交换允许的最大方块体积，避免一次法术遍历过多方块。 */
    private const val MAX_VOLUME = 32768

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val first = args.getArea(0, this.argc)
        val second = args.getArea(1, this.argc)
        if (first.shape.kind != AreaKind.CUBOID || second.shape.kind != AreaKind.CUBOID) {
            throw MishapBadLocation(first.shape.center, "bad_shape")
        }
        val a = Bounds.of(first.shape)
        val b = Bounds.of(second.shape)
        if (a.sizeX != b.sizeX || a.sizeY != b.sizeY || a.sizeZ != b.sizeZ) {
            throw MishapBadLocation(second.shape.center, "bad_shape")
        }
        if (a.volume > MAX_VOLUME) {
            throw MishapBadLocation(first.shape.center, "area_too_large")
        }
        if (a.overlaps(b)) {
            throw MishapBadLocation(first.shape.center, "bad_shape")
        }
        val level = env.world
        // 两个领域视为施法者的额外施法范围，这里只需要检查编辑权限
        for (x in 0 until a.sizeX) {
            for (y in 0 until a.sizeY) {
                for (z in 0 until a.sizeZ) {
                    env.assertPosInRangeForEditing(a.pos(x, y, z))
                    env.assertPosInRangeForEditing(b.pos(x, y, z))
                }
            }
        }

        val hasPlayer = level.getEntitiesOfClass(Player::class.java, a.box()).isNotEmpty() ||
            level.getEntitiesOfClass(Player::class.java, b.box()).isNotEmpty()
        val cost = 4L * MediaConstants.DUST_UNIT +
            (a.volume - 1).toLong() * MediaConstants.DUST_UNIT / 10L +
            (if (hasPlayer) 10L * MediaConstants.DUST_UNIT else 0L)
        return SpellAction.Result(
            Spell(level, a, b),
            cost,
            listOf(
                ParticleSpray.burst(first.shape.center, 1.5, 30),
                ParticleSpray.burst(second.shape.center, 1.5, 30),
            )
        )
    }

    /** 领域对应的方块网格范围（闭区间端点转换为最小角 + 尺寸）。 */
    private class Bounds(
        val minX: Int,
        val minY: Int,
        val minZ: Int,
        val sizeX: Int,
        val sizeY: Int,
        val sizeZ: Int,
    ) {
        val volume: Int
            get() = this.sizeX * this.sizeY * this.sizeZ

        val center: Vec3
            get() = Vec3(
                this.minX + this.sizeX / 2.0,
                this.minY + this.sizeY / 2.0,
                this.minZ + this.sizeZ / 2.0,
            )

        fun pos(x: Int, y: Int, z: Int): BlockPos =
            BlockPos(this.minX + x, this.minY + y, this.minZ + z)

        fun box(): AABB = AABB(
            this.minX.toDouble(), this.minY.toDouble(), this.minZ.toDouble(),
            (this.minX + this.sizeX).toDouble(),
            (this.minY + this.sizeY).toDouble(),
            (this.minZ + this.sizeZ).toDouble(),
        )

        fun overlaps(other: Bounds): Boolean =
            this.minX < other.minX + other.sizeX && other.minX < this.minX + this.sizeX &&
                this.minY < other.minY + other.sizeY && other.minY < this.minY + this.sizeY &&
                this.minZ < other.minZ + other.sizeZ && other.minZ < this.minZ + this.sizeZ

        companion object {
            private const val EPS = 1e-6

            fun of(shape: AreaShape): Bounds {
                val bounds = shape.bounds()
                val minX = floor(bounds[0] + EPS).toInt()
                val minY = floor(bounds[1] + EPS).toInt()
                val minZ = floor(bounds[2] + EPS).toInt()
                val maxX = ceil(bounds[3] - EPS).toInt() - 1
                val maxY = ceil(bounds[4] - EPS).toInt() - 1
                val maxZ = ceil(bounds[5] - EPS).toInt() - 1
                return Bounds(
                    minX, minY, minZ,
                    maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1,
                )
            }
        }
    }

    private class Spell(
        private val level: ServerLevel,
        private val a: Bounds,
        private val b: Bounds,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val volume = this.a.volume
            val statesA = arrayOfNulls<BlockState>(volume)
            val statesB = arrayOfNulls<BlockState>(volume)
            val tagsA = arrayOfNulls<CompoundTag>(volume)
            val tagsB = arrayOfNulls<CompoundTag>(volume)

            var index = 0
            for (x in 0 until this.a.sizeX) {
                for (y in 0 until this.a.sizeY) {
                    for (z in 0 until this.a.sizeZ) {
                        val posA = this.a.pos(x, y, z)
                        val posB = this.b.pos(x, y, z)
                        statesA[index] = this.level.getBlockState(posA)
                        statesB[index] = this.level.getBlockState(posB)
                        tagsA[index] = this.level.getBlockEntity(posA)
                            ?.saveWithFullMetadata(this.level.registryAccess())
                        tagsB[index] = this.level.getBlockEntity(posB)
                            ?.saveWithFullMetadata(this.level.registryAccess())
                        index++
                    }
                }
            }

            // 两阶段写入并通知邻接方块与客户端，同时抑制替换容器时的掉落物
            val updateFlags = Block.UPDATE_ALL or Block.UPDATE_SUPPRESS_DROPS
            index = 0
            for (x in 0 until this.a.sizeX) {
                for (y in 0 until this.a.sizeY) {
                    for (z in 0 until this.a.sizeZ) {
                        this.level.setBlock(this.b.pos(x, y, z), statesA[index]!!, updateFlags)
                        index++
                    }
                }
            }
            index = 0
            for (x in 0 until this.a.sizeX) {
                for (y in 0 until this.a.sizeY) {
                    for (z in 0 until this.a.sizeZ) {
                        this.level.setBlock(this.a.pos(x, y, z), statesB[index]!!, updateFlags)
                        index++
                    }
                }
            }
            index = 0
            for (x in 0 until this.a.sizeX) {
                for (y in 0 until this.a.sizeY) {
                    for (z in 0 until this.a.sizeZ) {
                        this.restoreBlockEntity(this.b.pos(x, y, z), tagsA[index])
                        this.restoreBlockEntity(this.a.pos(x, y, z), tagsB[index])
                        index++
                    }
                }
            }

            this.swapEntities()
        }

        private fun restoreBlockEntity(pos: BlockPos, tag: CompoundTag?) {
            if (tag == null) {
                return
            }
            val blockEntity = this.level.getBlockEntity(pos) ?: return
            tag.putInt("x", pos.x)
            tag.putInt("y", pos.y)
            tag.putInt("z", pos.z)
            blockEntity.loadWithComponents(
                TagValueInput.create(ProblemReporter.DISCARDING, this.level.registryAccess(), tag)
            )
            blockEntity.setChanged()
        }

        private fun swapEntities() {
            val movesA = this.level
                .getEntitiesOfClass(Entity::class.java, this.a.box())
                .map { it to it.position().subtract(this.a.center) }
            val movesB = this.level
                .getEntitiesOfClass(Entity::class.java, this.b.box())
                .map { it to it.position().subtract(this.b.center) }

            for ((entity, offset) in movesA) {
                this.moveEntity(entity, this.b.center.add(offset))
            }
            for ((entity, offset) in movesB) {
                this.moveEntity(entity, this.a.center.add(offset))
            }
        }

        private fun moveEntity(entity: Entity, target: Vec3) {
            if (entity is Player) {
                // 玩家走 TeleportTransition 以同步客户端位置，DELTA 标志保留当前速度
                entity.teleportTo(
                    this.level, target.x, target.y, target.z,
                    setOf(Relative.DELTA_X, Relative.DELTA_Y, Relative.DELTA_Z),
                    0.0f, 0.0f, false,
                )
            } else {
                entity.teleportTo(target.x, target.y, target.z)
            }
        }
    }
}
