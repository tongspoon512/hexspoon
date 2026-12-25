package dev.drtheo.spellwheel.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public abstract class AbstractWheelOptionWidget extends AbstractWidget {

    protected final Widget widget;

    protected final boolean hasIcon;

    protected AbstractWheelOptionWidget(int x, int y, int w, int h, Widget widget, boolean hasIcon) {
        super(x, y, w, h, Component.empty());

        this.widget = widget;
        this.hasIcon = hasIcon;

        this.setTooltip(Tooltip.create(widget.label()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.active && this.visible) {
            if (event.button() == 0 || event.button() == 1) {
                if (this.clicked(event.x(), event.y())) {
                    this.playDownSound(Minecraft.getInstance().getSoundManager());

                    if (event.button() == 0) this.onPress();
                    else this.onAltPress();

                    return true;
                }
            }
        }

        return false;
    }

    public void onPress() {
        Minecraft client = Minecraft.getInstance();
        Screen screen = client.screen;

        widget.run(client);

        if (screen != null && screen == client.screen && !widget.keepOpened() && !client.hasShiftDown())
            screen.onClose();
    }

    public void onAltPress() {
        widget.runAlt(Minecraft.getInstance());
    }

    protected abstract boolean clicked(double mouseX, double mouseY);

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
