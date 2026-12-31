package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * 思维之匙【14 字符乱码】：对坚守者在幽匿催发体上施放剥离意识后掉落。
 * 右键只显示提示，真正的召唤入口是对它打开 Create 的 Ponder 并看到最后一幕。
 */
public class ItemAnomalousThoughtKey extends Item {
    private static final String GARBLE_TAG = "garble";
    private static final String GARBLE_POOL = "ΞΨØЖΦΩΔΛΣΘΠΓϟϞϠϡѠѢѤѦѨѪѬѮѰѲѴѶѸѺ";
    public static final int GARBLE_LENGTH = 14;

    public ItemAnomalousThoughtKey(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String garble = garbleOf(stack);
        if (garble != null && !garble.isEmpty()) {
            // 用原版 OBFUSCATED（§k）样式让括号内的乱码每帧自动替换为闪动字符。
            Component obfuscatedGarble = Component.literal(garble).withStyle(ChatFormatting.OBFUSCATED);
            return Component.translatable("item.hexcreating.anomalous_thought_key.named", obfuscatedGarble);
        }
        return Component.translatable("item.hexcreating.anomalous_thought_key");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("hexcreating.boss.key_hint"));
        }
        return InteractionResult.SUCCESS;
    }

    public static String garbleOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        return data.copyTag().getStringOr(GARBLE_TAG, "");
    }

    public static ItemStack createKeyStack(ServerLevel level) {
        StringBuilder sb = new StringBuilder(GARBLE_LENGTH);
        for (int i = 0; i < GARBLE_LENGTH; i++) {
            sb.append(GARBLE_POOL.charAt(level.getRandom().nextInt(GARBLE_POOL.length())));
        }
        ItemStack stack = new ItemStack(HexCreatingBossItems.ANOMALOUS_THOUGHT_KEY);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(GARBLE_TAG, sb.toString()));
        return stack;
    }
}
