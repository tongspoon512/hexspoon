package dev.drtheo.spellwheel.client.ui;

import dev.drtheo.spellwheel.client.I18n;
import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.action.Action;
import dev.drtheo.spellwheel.client.ui.action.SwitchPageAction;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public final class Widget {

    private static final Icon.Item EMPTY_ICON = new Icon.Item(Items.BARRIER);

    public static final int NORMAL_COLOR = 0x2c2c2c;
    public static final int HOVER_COLOR = 0x3c8527;

    private final Component label;
    private Icon preview;

    private final Action actions;
    private final boolean keepOpened;

    private int normalColor = NORMAL_COLOR;
    private int hoverColor = HOVER_COLOR;

    public Widget(Component label, Icon preview, Action actions, boolean keepOpened) {
        this.label = label;
        this.preview = preview;
        this.actions = actions;
        this.keepOpened = keepOpened;
    }

    public Widget(Component label, Icon icon, Action... actions) {
        this(label, icon, Action.and(actions), false);
    }

    public void run(Minecraft client) {
        if (actions == null)
            return;

        actions.run(client, this);
    }

    public void runAlt(Minecraft client) {
        if (actions == null)
            return;

        actions.runAlt(client, this);
    }

    public static Widget empty(int page) {
        return empty(page, page);
    }

    public static Widget empty(int page, int realPage) {
        boolean allowEmpty = WheelClientConfig.get().allowEmpty;
        Component name = I18n.emptyWidget();

        if (allowEmpty)
            name = I18n.numbered(page, name);

        return new Widget(name, EMPTY_ICON, allowEmpty ? new SwitchPageAction(realPage) : null, !allowEmpty);
    }

    public Component label() {
        return label;
    }

    public Icon preview() {
        return preview;
    }

    public void setPreview(Icon preview) {
        this.preview = preview;
    }

    @Nullable
    public Action actions() {
        return actions;
    }

    public boolean keepOpened() {
        return keepOpened;
    }

    public int currentColor() {
        return normalColor;
    }

    public int hoverColor() {
        return hoverColor;
    }

    public void setNormalColor(int normalColor) {
        this.normalColor = normalColor;
    }

    public void setHoverColor(int hoverColor) {
        this.hoverColor = hoverColor;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null || obj.getClass() != this.getClass()) return false;
        var that = (Widget) obj;
        return Objects.equals(this.label, that.label) &&
                Objects.equals(this.preview, that.preview) &&
                Objects.equals(this.actions, that.actions) &&
                this.keepOpened == that.keepOpened;
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, preview, actions, keepOpened);
    }
}
