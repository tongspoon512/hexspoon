package dev.drtheo.spellwheel.client.ui.action;

import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import dev.drtheo.spellwheel.client.I18n;
import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.Widget;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import dev.drtheo.spellwheel.client.util.HandUtil;
import dev.drtheo.spellwheel.client.util.StackInHand;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

public class IconChangeAction implements Action {

    private final int page;

    private final Icon defIcon;
    private final int confirmColor;

    private boolean primed;

    public IconChangeAction(int page, Icon defIcon, int confirmColor) {
        this.page = page;

        this.defIcon = defIcon;
        this.confirmColor = confirmColor;
    }

    @Override
    public void runAlt(Minecraft client, Widget widget) {
        if (primed) {
            StackInHand spellbook = HandUtil.getItem(ItemSpellbook.class);

            if (spellbook == null) {
                primed = false;
                return;
            }

            ItemStack iconSource = client.player.getItemInHand(spellbook.inverseHand());
            Icon icon = iconSource.isEmpty() ? defIcon : new Icon.Item(iconSource.copy());

            boolean success = WheelClientConfig.setIcon(spellbook.stack(), page, icon);

            if (!success) {
                client.player.sendOverlayMessage(I18n.noIcon());
                return;
            }

            widget.setPreview(icon);

            widget.setHoverColor(Widget.HOVER_COLOR);
            primed = false;
        } else {
            client.player.sendOverlayMessage(I18n.youSure());

            widget.setHoverColor(confirmColor);
            primed = true;
        }
    }
}
