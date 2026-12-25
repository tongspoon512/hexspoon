package dev.drtheo.spellwheel.client.ui;

import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.action.OpenAction;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;

public class DoubleWheelScreen extends AbstractWheelScreen {

    private final WidgetSet outer;
    private final WidgetSet inner;

    public DoubleWheelScreen(WidgetSet outer, WidgetSet inner) {
        this.outer = outer;
        this.inner = inner;
    }

    @Override
    protected void init() {
        SpellWheelConfig config = WheelClientConfig.get();
        outer.forEach((slot, widget) -> addRenderableWidget(this.createWidgetButton(config, widget, slot, false)));
        inner.forEach((slot, widget) -> addRenderableWidget(this.createWidgetButton(config, widget, slot, true)));
    }

    public static AbstractWheelScreen tryCreate(CompoundTag iotas, MutableComponent[] names, int maxPage, int page) {
        if (maxPage <= WidgetSet.SET_SIZE)
            return SingleWheelScreen.tryCreate(iotas, names, maxPage, page);

        int start = WheelClientConfig.get().openLast ? Math.max(0, page - 1) : 0;
        WidgetSet outer = WheelScreen.buildPages(iotas, names, start, maxPage);
        WidgetSet inner = buildChapters(iotas, names, maxPage);

        return new DoubleWheelScreen(outer, inner);
    }

    private static WidgetSet buildChapters(CompoundTag iotas, MutableComponent[] names, int maxPage) {
        return WheelScreen.buildChapters((i, n, o, m)
                -> OpenAction.double0(() -> WheelScreen.buildPages(i, n, o, m),
                () -> buildChapters(i, n, m)), iotas, names, maxPage
        );
    }
}
