package dev.hexspoon.neoforge

import dev.hexspoon.items.ItemSanityConsumable
import dev.hexspoon.items.ItemScryingLensAssembly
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
    lateinit var SOUL_ELIXIR: Item
        private set
    lateinit var CALMING_POTION: Item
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

        val elixirId = HexSpoon.id("soul_elixir")
        SOUL_ELIXIR = ItemSanityConsumable(
            Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)
                .setId(ResourceKey.create(Registries.ITEM, elixirId)),
            ItemSanityConsumable.Kind.SOUL_ELIXIR
        )
        reg.accept(SOUL_ELIXIR, elixirId)

        val calmingId = HexSpoon.id("calming_potion")
        CALMING_POTION = ItemSanityConsumable(
            Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)
                .setId(ResourceKey.create(Registries.ITEM, calmingId)),
            ItemSanityConsumable.Kind.CALMING_POTION
        )
        reg.accept(CALMING_POTION, calmingId)
    }
}
