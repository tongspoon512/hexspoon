package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * HexCreating Boss 专属物品。仅加载 Create 时由双端 {@code HexCreatingRegistration} 注册。
 * <p>
 * 思维之匙刻意不加入 {@code HexCreatingItems}，因此不会出现在创造栏与 JEI 中。
 */
public final class HexCreatingBossItems {
    public static final String MOD_ID = "hexcreating";
    private static final Map<Identifier, Item> ITEMS = new LinkedHashMap<>();

    public static final Item ANOMALOUS_THOUGHT_KEY = register("anomalous_thought_key",
        p -> new ItemAnomalousThoughtKey(p.stacksTo(1).rarity(Rarity.EPIC)));
    public static final Item TRUTH_PAGE = register("truth_page",
        p -> new ItemTruthPage(p.stacksTo(16).rarity(Rarity.RARE)));

    private HexCreatingBossItems() {
    }

    public static void registerItems(BiConsumer<Item, Identifier> r) {
        ITEMS.forEach((id, item) -> r.accept(item, id));
    }

    public static Map<Identifier, Item> all() {
        return ITEMS;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static Item register(String path, Function<Item.Properties, Item> factory) {
        Identifier id = id(path);
        Item item = factory.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)));
        ITEMS.put(id, item);
        return item;
    }
}
