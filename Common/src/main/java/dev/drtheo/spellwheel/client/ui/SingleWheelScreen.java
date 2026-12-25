package dev.drtheo.spellwheel.client.ui;

import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.action.OpenAction;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;

public class SingleWheelScreen extends AbstractWheelScreen {

    private final WidgetSet widgets;
    private final AbstractWheelOptionWidget[] optionWidgets;

    public SingleWheelScreen(WidgetSet set) {
        this.widgets = set;
        this.optionWidgets = new AbstractWheelOptionWidget[set.widgets.length];
    }

    @Override
    protected void init() {
        SpellWheelConfig config = WheelClientConfig.get();

        widgets.forEach((slot, widget) -> addRenderableWidget(
                optionWidgets[slot.ordinal()] = this.createWidgetButton(config, widget, slot, false)));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (super.keyPressed(event))
            return true;

        KeyMapping[] hotbar = minecraft.options.keyHotbarSlots;

        for (int l = 0; l < hotbar.length; l++) {
            if (hotbar[l].matches(event)) {
                this.simulateClick(l);
                return true;
            }
        }

        return false;
    }

    public void simulateClick(int index) {
        AbstractWheelOptionWidget widget = this.optionWidgets[index];

        if (widget == null)
            return;

        widget.onPress();
    }

    public static AbstractWheelScreen tryCreate(CompoundTag iotas, MutableComponent[] names, int maxPage, int page) {
        WidgetSet widgets;

        if (maxPage > WidgetSet.SET_SIZE) {
            widgets = WheelScreen.buildChapters(
                    (i, n, o, m) -> OpenAction.single(()
                            -> WheelScreen.buildPages(i, n, o, m)), iotas, names, maxPage);
        } else {
            widgets = WheelScreen.buildPages(iotas, names, 0, maxPage);
        }

        return new SingleWheelScreen(widgets);
    }
}
