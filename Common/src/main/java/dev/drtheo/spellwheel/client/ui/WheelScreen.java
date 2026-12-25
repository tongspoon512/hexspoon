package dev.drtheo.spellwheel.client.ui;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.utils.NBTHelper;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import dev.drtheo.spellwheel.client.I18n;
import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.action.IconChangeAction;
import dev.drtheo.spellwheel.client.ui.action.OpenAction;
import dev.drtheo.spellwheel.client.ui.action.SwitchPageAction;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import dev.drtheo.spellwheel.client.util.SpellbookUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public interface WheelScreen {

    static Optional<Screen> tryCreate(Minecraft client) {
        if (client.player == null) return Optional.empty();

        ItemStack spellBook = SpellbookUtil.getSpellbook(client.player);
        if (spellBook == null) return Optional.empty();

        int maxPage = ItemSpellbook.highestPage(spellBook);
        if (maxPage == 0) return Optional.empty();

        CompoundTag iotas = NBTHelper.getCompound(spellBook, ItemSpellbook.TAG_PAGES);
        if (iotas == null) iotas = new CompoundTag();
        MutableComponent[] names = SpellbookUtil.getPageNames(spellBook);

        int page = ItemSpellbook.getPage(spellBook, -1);

        return Optional.of(WheelClientConfig.get().compact
                ? DoubleWheelScreen.tryCreate(iotas, names, maxPage, page)
                : SingleWheelScreen.tryCreate(iotas, names, maxPage, page));
    }

    Icon BOOK_ICON = new Icon.Item(Items.BOOK);
    Icon DEFAULT_ICON = new Icon.Item(Items.PAPER);

    static WidgetSet buildChapters(PageBuilder builder, CompoundTag iotas, MutableComponent[] names, int maxPages) {
        int chapters = Math.min((int) Math.ceil(maxPages / (double) WidgetSet.SET_SIZE), WidgetSet.SET_SIZE);
        WidgetSet widgets = new WidgetSet();

        for (int i = 0; i < chapters; i++) {
            int pageOffset = i * WidgetSet.SET_SIZE;
            int maxChapterPage = Math.min(pageOffset + WidgetSet.SET_SIZE, maxPages);

            MutableComponent label = I18n.chapter(i);

            for (int j = pageOffset; j < maxChapterPage; j++) {
                int page = j + 1;

                if (!iotas.contains(String.valueOf(page)))
                    continue;

                MutableComponent pageName = j < names.length ? names[j] : null;
                label = label.append(Component.literal("\n - ")
                        .append(I18n.page(pageName, page))
                        .withStyle(ChatFormatting.GRAY));
            }

            label = I18n.numbered(i + 1, label);
            widgets.set(i, new Widget(label, BOOK_ICON, builder.createPages(iotas, names, pageOffset, maxPages)));
        }

        if (chapters < WidgetSet.SET_SIZE) {
            for (int i = chapters; i < WidgetSet.SET_SIZE; i++) {
                widgets.set(i, Widget.empty(i, 8 * WidgetSet.SET_SIZE));
            }
        }

        return widgets;
    }

    @FunctionalInterface
    interface PageBuilder {
        OpenAction createPages(CompoundTag iotas, MutableComponent[] names, int offset, int maxPages);
    }

    static WidgetSet buildPages(CompoundTag iotas, MutableComponent[] names, int start, int maxPages) {
        WidgetSet widgets = new WidgetSet();

        for (int i = 0; i < WidgetSet.SET_SIZE; i++) {
            int pageIdx = start + i;
            Tag tag = iotas.get(String.valueOf(pageIdx + 1));
            CompoundTag compoundTag = tag instanceof CompoundTag c ? c : null;
            MutableComponent name = pageIdx >= 0 && pageIdx < names.length ? names[pageIdx] : null;

            widgets.set(i, compoundTag == null ? Widget.empty(pageIdx + 1) : createPageWidget(name, compoundTag, pageIdx + 1, start));
        }

        return widgets;
    }

    private static Widget createPageWidget(@Nullable MutableComponent name, @Nullable CompoundTag iotas, int page, int offset) {
        MutableComponent label = I18n.numbered(page - offset, I18n.page(name, page));
        Icon icon = WheelClientConfig.getIconOr(name, iotas, DEFAULT_ICON);

        if (iotas != null) {
            Component displayIota = IotaType.getDisplay(iotas);
            label.append("\n").append(Component.translatable("hexcasting.spelldata.onitem", displayIota));
        }

        return new Widget(label, icon, new SwitchPageAction(page), new IconChangeAction(page, DEFAULT_ICON, 0x7f0000));
    }
}
