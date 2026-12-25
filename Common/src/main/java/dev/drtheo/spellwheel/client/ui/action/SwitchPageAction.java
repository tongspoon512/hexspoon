package dev.drtheo.spellwheel.client.ui.action;

import at.petrak.hexcasting.common.items.magic.ItemPackagedHex;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import dev.drtheo.spellwheel.client.I18n;
import dev.drtheo.spellwheel.client.ui.Widget;
import dev.drtheo.spellwheel.client.util.HandUtil;
import dev.drtheo.spellwheel.client.util.SpellbookUtil;
import dev.drtheo.spellwheel.client.util.StackInHand;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

public record SwitchPageAction(int targetPage) implements Action {

    @Override
    public void run(Minecraft client, Widget widget) {
        if (client.player == null)
            return;

        // Prefer main hand: https://github.com/FallingColors/HexMod/blob/fbe014fe77d058f1dc0c386eac870746c784c1be/Common/src/main/java/at/petrak/hexcasting/client/ShiftScrollListener.java#L39-L44
        StackInHand spellbook = HandUtil.getItem(ItemSpellbook.class);

        if (spellbook == null)
            return;

        int currentPage = ItemSpellbook.getPage(spellbook.stack(), -1);

        if (currentPage == -1)
            return;

        SpellbookUtil.scroll(currentPage - targetPage, spellbook.hand());

        if (client.hasControlDown()) this.tryCast(client, spellbook);
    }

    private void tryCast(Minecraft client, StackInHand spellbook) {
        InteractionHand trinketHand = spellbook.inverseHand();
        StackInHand trinket = HandUtil.getPriorityItem(ItemPackagedHex.class, trinketHand);

        if (trinket == null) {
            Component itemName = client.player.getItemInHand(trinketHand).getDisplayName();
            client.player.sendOverlayMessage(I18n.notArtifact(itemName));
            return;
        }

        client.gameMode.useItem(client.player, trinketHand);
    }
}
