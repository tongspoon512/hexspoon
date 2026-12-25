package dev.drtheo.spellwheel.client.util;

import at.petrak.hexcasting.api.utils.NBTHelper;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.common.msgs.MsgShiftScrollC2S;
import at.petrak.hexcasting.xplat.IClientXplatAbstractions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SpellbookUtil {

    enum Direction {
        FORWARDS(1),
        BACKWARDS(-1);

        private final int multiplier;

        Direction(int multiplier) {
            this.multiplier = multiplier;
        }

        public static Direction fromSign(int sign) {
            return sign > 0 ? FORWARDS : BACKWARDS;
        }
    }

    public static void scroll(int pages, InteractionHand hand) {
        if (pages == 0) return;

        Direction direction = Direction.fromSign(pages);
        MsgShiftScrollC2S packet = new MsgShiftScrollC2S(
                hand == InteractionHand.MAIN_HAND ? direction.multiplier : 0,
                hand == InteractionHand.OFF_HAND ? direction.multiplier : 0,
                false
        );

        while (pages != 0) {
            IClientXplatAbstractions.INSTANCE.sendPacketToServer(packet);
            pages -= direction.multiplier;
        }
    }

    public static ItemStack getSpellbook(Player player) {
        ItemStack offStack = player.getOffhandItem();
        if (offStack.getItem() instanceof ItemSpellbook) return offStack;

        ItemStack mainStack = player.getMainHandItem();
        if (mainStack.getItem() instanceof ItemSpellbook) return mainStack;

        return null;
    }

    public static @Nullable MutableComponent[] getPageNames(ItemStack spellBook) {
        CompoundTag names = NBTHelper.getCompound(spellBook, ItemSpellbook.TAG_PAGE_NAMES);
        int shiftedIdx = Math.max(1, ItemSpellbook.highestPage(spellBook));

        MutableComponent[] components = new MutableComponent[shiftedIdx];

        for (int i = 1; i < shiftedIdx + 1; i++) {
            String nameKey = String.valueOf(i);
            Tag nameTag = names == null ? null : names.get(nameKey);

            components[i - 1] = parseName(nameTag);
        }

        return components;
    }

    public static @Nullable MutableComponent getPageName(ItemStack spellBook, int page) {
        CompoundTag names = NBTHelper.getCompound(spellBook, ItemSpellbook.TAG_PAGE_NAMES);
        if (names == null) return null;

        return parseName(names.get(String.valueOf(page)));
    }

    private static @Nullable MutableComponent parseName(@Nullable Tag nameTag) {
        if (nameTag == null) return null;

        Component parsed = ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, nameTag)
                .result().orElse(null);
        if (parsed != null) {
            return parsed.copy();
        }

        // 兼容旧存档中直接以 JSON/纯文本字符串保存的页名
        return nameTag.asString().map(Component::literal).orElse(null);
    }

    public static @Nullable CompoundTag getPageIota(ItemStack spellBook, int page) {
        CompoundTag tag = NBTHelper.getCompound(spellBook, ItemSpellbook.TAG_PAGES);
        if (tag == null) return null;

        Tag iotaTag = tag.get(String.valueOf(page));

        if (iotaTag instanceof CompoundTag compoundTag)
            return compoundTag;

        return null;
    }
}
