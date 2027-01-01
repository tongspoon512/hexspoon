package dev.hexspoon.sanity;

import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.config.SanityServerConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/**
 * 真理之册页的呓语词条读取与铭刻逻辑。
 * <p>
 * 数据存放在物品 {@code CUSTOM_DATA} 的 {@code hexspoon:truth_verse}（0~11）；
 * 同一玩家身上同名词条不叠加，多部位同时佩戴只生效一次。
 * 本类不引用任何 Create 或 hexcreating 类，确保非 Create 环境可安全加载。
 */
public final class SanityTruthVerse {
    public static final String NBT_KEY = "hexspoon:truth_verse";
    public static final int VERSE_COUNT = 12;

    private SanityTruthVerse() {}

    public static int verseOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return -1;
        }
        return data.copyTag().getIntOr(NBT_KEY, -1);
    }

    /** 将指定呓语词条铭刻到单个物品上（覆盖旧的真理词条，不删除原有其它 Lore）。 */
    public static void imprint(ItemStack target, int verse) {
        if (target == null || target.isEmpty() || verse < 0 || verse >= VERSE_COUNT) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putInt(NBT_KEY, verse));

        ItemLore lore = target.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        List<Component> kept = new ArrayList<>();
        for (Component line : lore.lines()) {
            if (line.getContents() instanceof TranslatableContents tc) {
                String key = tc.getKey();
                if (key.startsWith("hexcreating.truth_verse.name.")
                    || key.startsWith("hexcreating.truth_verse.desc.")) {
                    continue;
                }
            }
            kept.add(line);
        }
        kept.add(Component.translatable("hexcreating.truth_verse.name." + verse)
            .withStyle(style -> style.withColor(0xD8B4FE).withItalic(false)));
        kept.add(Component.translatable("hexcreating.truth_verse.desc." + verse)
            .withStyle(style -> style.withColor(0x9E8FB8).withItalic(false)));
        target.set(DataComponents.LORE, new ItemLore(kept));
    }

    /** 玩家当前手持（主/副手）或穿戴（四件护甲）的物品上是否带有指定词条。 */
    public static boolean hasVerse(Player player, int verse) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer) || verse < 0 || verse >= VERSE_COUNT) {
            return false;
        }
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        if (cfg != null && !cfg.getEnableTruthVerses()) {
            return false;
        }
        if (stackHasVerse(player.getMainHandItem(), verse)
            || stackHasVerse(player.getOffhandItem(), verse)) {
            return true;
        }
        return stackHasVerse(player.getItemBySlot(EquipmentSlot.HEAD), verse)
            || stackHasVerse(player.getItemBySlot(EquipmentSlot.CHEST), verse)
            || stackHasVerse(player.getItemBySlot(EquipmentSlot.LEGS), verse)
            || stackHasVerse(player.getItemBySlot(EquipmentSlot.FEET), verse);
    }

    private static boolean stackHasVerse(ItemStack stack, int verse) {
        return verseOf(stack) == verse;
    }
}
