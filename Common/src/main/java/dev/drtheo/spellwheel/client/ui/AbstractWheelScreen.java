package dev.drtheo.spellwheel.client.ui;

import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public abstract class AbstractWheelScreen extends Screen implements WheelScreen {

    protected AbstractWheelScreen() {
        super(Component.empty());
    }

    protected AbstractWheelOptionWidget createWidgetButton(SpellWheelConfig config, Widget widget, WidgetSlot slot, boolean inner) {
        return switch (config.displayMode) {
            case CIRCLE -> this.createCircle(config, widget, slot, inner);
            case SQUARE -> this.createSquare(config, widget, slot);
        };
    }

    protected AbstractWheelOptionWidget createSquare(SpellWheelConfig config, Widget widget, WidgetSlot slot) {
        return new WheelOptionWidget(
                slot.getX(width), slot.getY(height),
                widget, slot.getXOffset(), slot.getYOffset(),
                config.outer.size, config.outer.spread, true
        );
    }

    protected AbstractWheelOptionWidget createCircle(SpellWheelConfig config, Widget widget, WidgetSlot slot, boolean inner) {
        int cx = width / 2;
        int cy = height / 2;

        float innerRadius = inner ? config.inner.innerRadius : config.outer.innerRadius;
        float outerRadius = inner ? config.inner.outerRadius : config.outer.outerRadius;

        return new CircleWheelOptionWidget(
                cx, cy, innerRadius, outerRadius, slot, widget, true
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (super.keyPressed(event))
            return true;

        if (minecraft.options.keyInventory.matches(event)) {
            super.onClose();
            return true;
        }

        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
