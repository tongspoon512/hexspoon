package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * 真理之册页在铁砧上的赋词逻辑与 NBT 标记读写。
 */
public final class HexCreatingBossAnvil {
    public static final String TRUTH_LORE_TAG = "hexcreating:truth_lore";
    private static final int LORE_COLOR = 0xB56BFF;

    private HexCreatingBossAnvil() {
    }

    public static Component verseLine(int verse) {
        return Component.translatable("hexcreating.truth_page.verse." + verse)
            .withStyle(ChatFormatting.ITALIC)
            .withColor(LORE_COLOR);
    }

    public static void applyLore(ItemStack stack, Component line, String nbtText) {
        ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        stack.set(DataComponents.LORE, lore.withLineAdded(line));
        CustomData.update(DataComponents.CUSTOM_DATA, stack,
            tag -> tag.putString(TRUTH_LORE_TAG, nbtText));
    }

    public static boolean hasTruthLore(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        return data.copyTag().contains(TRUTH_LORE_TAG);
    }

    public static int verseFromPage(ItemStack page, RandomSource random) {
        int verse = ItemTruthPage.verseOf(page, -1);
        if (verse < 0 || verse >= ItemTruthPage.VERSE_COUNT) {
            verse = random.nextInt(ItemTruthPage.VERSE_COUNT);
        }
        return verse;
    }
}
