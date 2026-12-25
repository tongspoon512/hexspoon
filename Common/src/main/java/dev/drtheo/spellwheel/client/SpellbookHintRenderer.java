package dev.drtheo.spellwheel.client;

import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.common.lib.HexItems;
import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * 在快捷栏与副手槽的法术书上绘制当前页码与图标提示。
 * 由平台 HUD 层在快捷栏之后调用，替代上游的 GuiMixin。
 */
public final class SpellbookHintRenderer {

    private static final int SLOT_STRIDE = 20;
    private static final int SLOT_ITEM_OFFSET = 3;
    private static final int OFFHAND_GAP = 29;

    private SpellbookHintRenderer() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) return;
        if (!WheelClientConfig.get().itemHints) return;

        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();

        int hotbarLeft = guiWidth / 2 - 91;
        int itemY = guiHeight - 22 + SLOT_ITEM_OFFSET;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = minecraft.player.getInventory().getItem(i);
            if (stack.getItem() == HexItems.SPELLBOOK) {
                renderHint(minecraft, graphics, stack, hotbarLeft + SLOT_ITEM_OFFSET + i * SLOT_STRIDE, itemY);
            }
        }

        ItemStack offhand = minecraft.player.getOffhandItem();
        if (offhand.getItem() == HexItems.SPELLBOOK) {
            renderHint(minecraft, graphics, offhand, hotbarLeft - OFFHAND_GAP + SLOT_ITEM_OFFSET, itemY);
        }
    }

    private static void renderHint(Minecraft minecraft, GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        int currentPage = ItemSpellbook.getPage(stack, -1);
        if (currentPage == -1) return;

        graphics.text(minecraft.font, String.valueOf(currentPage), x, y, 0xFFFFFF, true);

        Icon icon = WheelClientConfig.getIconOr(stack, null);
        if (icon == null) return;

        float scale = 0.4f;
        float size = (16 / 2f) * (1 - scale);

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + size, y + size);
        pose.scale(scale, scale);
        icon.render(graphics, 0, 0);
        pose.popMatrix();
    }
}
