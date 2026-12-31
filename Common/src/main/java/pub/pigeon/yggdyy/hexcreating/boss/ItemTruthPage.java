package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;
import java.util.function.Consumer;

/**
 * 真理之册页：Boss 固定掉落 1 张，页脚带一句随机斜体呓语；
 * 可在铁砧上为任意物品写入斜体描述，也是立方框架配方的中心材料。
 */
public class ItemTruthPage extends Item {
    public static final int VERSE_COUNT = 12;
    private static final String VERSE_TAG = "verse";

    public ItemTruthPage(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        if (stack.has(DataComponents.LORE)) {
            return;
        }
        int verse = verseOf(stack, -1);
        if (verse >= 0) {
            tooltip.accept(HexCreatingBossAnvil.verseLine(verse));
        }
    }

    public static int verseOf(ItemStack stack, int fallback) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return fallback;
        }
        return data.copyTag().getIntOr(VERSE_TAG, fallback);
    }

    public static ItemStack createPageStack(ServerLevel level, int forcedVerse) {
        int verse = forcedVerse >= 0 && forcedVerse < VERSE_COUNT
            ? forcedVerse : level.getRandom().nextInt(VERSE_COUNT);
        ItemStack stack = new ItemStack(HexCreatingBossItems.TRUTH_PAGE);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(VERSE_TAG, verse));
        stack.set(DataComponents.LORE, new ItemLore(List.of(HexCreatingBossAnvil.verseLine(verse))));
        return stack;
    }
}
