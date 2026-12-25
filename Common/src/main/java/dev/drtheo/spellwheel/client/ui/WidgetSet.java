package dev.drtheo.spellwheel.client.ui;

import java.util.function.BiConsumer;

public class WidgetSet {
    public static final int SET_SIZE = 8;
    protected final Widget[] widgets = new Widget[SET_SIZE];

    public WidgetSet() {
    }

    public void set(int index, Widget widget) {
        widgets[index] = widget;
    }

    public Widget get(int index) {
        if (index < 0 || index > widgets.length - 1)
            return null;

        return widgets[index];
    }

    public void forEach(BiConsumer<WidgetSlot, Widget> action) {
        for (int i = 0; i < SET_SIZE; i++) {
            action.accept(WidgetSlot.VALUES[i], widgets[i]);
        }
    }
}
