package ram.talia.moreiotas.common.casting.actions.strings

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import com.mojang.datafixers.util.Either
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.network.Filterable
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.WritableBookContent
import net.minecraft.world.level.block.entity.LecternBlockEntity
import net.minecraft.world.level.block.entity.SignBlockEntity
import net.minecraft.world.level.block.entity.SignText
import net.minecraft.world.phys.Vec3
import ram.talia.moreiotas.api.getStringOrList
import ram.talia.moreiotas.api.mod.MoreIotasConfig

object OpSetBlockString : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        val stringOrList = args.getStringOrList(1, argc)

        env.assertVecInRange(pos.center)

        // 按目标方块类型校验文本长度，超限在扣费前抛 mishap
        when (val blockEntity = env.world.getBlockEntity(pos)) {
            is SignBlockEntity -> {
                val lines = signLines(stringOrList)
                if (lines.size > SignText.LINES) {
                    throw MishapInvalidIota.of(args[1], 0, "string.max_size", SignText.LINES, lines.size)
                }
                for (line in lines) {
                    if (line.length > MAX_SIGN_LINE_LENGTH) {
                        throw MishapInvalidIota.of(args[1], 0, "string.max_size", MAX_SIGN_LINE_LENGTH, line.length)
                    }
                }
            }
            is LecternBlockEntity -> {
                val pages = bookPages(stringOrList)
                if (pages.size > WritableBookContent.MAX_PAGES) {
                    throw MishapInvalidIota.of(args[1], 0, "string.max_size", WritableBookContent.MAX_PAGES, pages.size)
                }
                for (page in pages) {
                    if (page.length > WritableBookContent.PAGE_EDIT_LENGTH) {
                        throw MishapInvalidIota.of(
                            args[1], 0, "string.max_size", WritableBookContent.PAGE_EDIT_LENGTH, page.length
                        )
                    }
                }
            }
            else -> {}
        }

        return SpellAction.Result(
            Spell(pos, stringOrList),
            MoreIotasConfig.setBlockStringCost,
            listOf(ParticleSpray.burst(Vec3.atCenterOf(pos), 1.0))
        )
    }

    private data class Spell(val pos: BlockPos, val stringOrList: Either<String, List<String>>) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val blockEntity = env.world.getBlockEntity(pos)

            when (blockEntity) {
                is SignBlockEntity -> {
                    val editor = blockEntity.getPlayerWhoMayEdit()
                    if (editor != null && editor != env.castingEntity?.uuid) {
                        return
                    }

                    blockEntity.setText(makeSignText(signLines(stringOrList)), true)
                }

                is LecternBlockEntity -> {
                    val stack = blockEntity.book
                    if (!stack.`is`(Items.WRITABLE_BOOK)) {
                        return
                    }

                    val book = stack.copy()
                    val pages = bookPages(stringOrList)
                    book.set(
                        DataComponents.WRITABLE_BOOK_CONTENT,
                        WritableBookContent(pages.map { Filterable.passThrough(it) })
                    )
                    blockEntity.setBook(book)
                }

                else -> return
            }

            blockEntity.setChanged()
            val blockState = env.world.getBlockState(pos)
            env.world.sendBlockUpdated(pos, blockState, blockState, 3)
        }

        private fun makeSignText(lines: List<String>): SignText {
            val messages = arrayOf(
                Component.literal(lines.getOrElse(0) { "" }),
                lines.getOrNull(1)?.let { Component.literal(it) } ?: Component.empty(),
                lines.getOrNull(2)?.let { Component.literal(it) } ?: Component.empty(),
                lines.getOrNull(3)?.let { Component.literal(it) } ?: Component.empty()
            )
            return SignText(messages, messages.copyOf(), DyeColor.BLACK, false)
        }
    }

    /** 告示牌单行文本上限（与服务端/客户端编辑限制保持一致）。 */
    private const val MAX_SIGN_LINE_LENGTH = 384

    private fun signLines(stringOrList: Either<String, List<String>>): List<String> =
        stringOrList.map(
            { string -> string.split("\n") },
            { list -> list.flatMap { it.split("\n") } },
        )

    private fun bookPages(stringOrList: Either<String, List<String>>): List<String> =
        stringOrList.map(
            { string -> listOf(string) },
            { list -> list },
        )
}
