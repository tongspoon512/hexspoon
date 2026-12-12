package dev.hexspoon.neoforge

import at.petrak.hexcasting.common.items.ItemScryingLensAssembly
import dev.hexspoon.HexSpoon
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.Rarity
import java.util.function.BiConsumer

/**
 * HexSpoon 在 NeoForge 侧注册的物品：探知透镜组与缓释锯。
 */
object HexSpoonItems {
    lateinit var LENS_ASSEMBLY: Item
        private set
    lateinit var SLOW_RELEASE_SAW: Item
        private set

    fun registerItems(reg: BiConsumer<Item, Identifier>) {
        val lensId = HexSpoon.id("lens_assembly")
        LENS_ASSEMBLY = ItemScryingLensAssembly(
            Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
                .setId(ResourceKey.create(Registries.ITEM, lensId))
        )
        reg.accept(LENS_ASSEMBLY, lensId)

        val sawId = HexSpoon.id("slow_release_saw")
        SLOW_RELEASE_SAW = Item(
            Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)
                .setId(ResourceKey.create(Registries.ITEM, sawId))
        )
        reg.accept(SLOW_RELEASE_SAW, sawId)
    }
}
