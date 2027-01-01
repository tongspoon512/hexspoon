package dev.hexspoon.items;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.util.function.BiConsumer;

/** Common 层物品注册持有类，供双端入口注册，避免 Common 代码依赖特定平台包。 */
public final class HexSpoonCommonItems {
    private HexSpoonCommonItems() {}

    private static final Identifier DELIRIUM_ID = Identifier.fromNamespaceAndPath("hexspoon", "delirium_residue");

    public static final Item DELIRIUM_RESIDUE = new ItemDeliriumResidue(
        new Item.Properties()
            .stacksTo(64)
            .rarity(Rarity.UNCOMMON)
            .setId(ResourceKey.create(Registries.ITEM, DELIRIUM_ID))
    );

    public static void registerItems(BiConsumer<Item, Identifier> r) {
        r.accept(DELIRIUM_RESIDUE, DELIRIUM_ID);
    }
}
