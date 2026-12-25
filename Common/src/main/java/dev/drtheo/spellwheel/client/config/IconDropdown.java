package dev.drtheo.spellwheel.client.config;

import dev.drtheo.spellwheel.client.ui.util.Icon;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import me.shedaniel.clothconfig2.impl.builders.DropdownMenuBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.Set;
import java.util.function.Function;

public final class IconDropdown {

    private IconDropdown() { }

    @FunctionalInterface
    public interface IconRenderer {
        void render(GuiGraphicsExtractor graphics, Icon icon, int x, int y);
    }

    public static MapEntryWidgetFactory<Icon> factory(Set<Icon> suggestions) {
        return factory(suggestions, IconDropdown::renderDefault);
    }

    public static MapEntryWidgetFactory<Icon> factory(Set<Icon> suggestions, IconRenderer iconRenderer) {
        return (label, current, save) -> {
            if (current == null) {
                throw new IllegalArgumentException(
                    "Icon dropdown requires a non-null initial value. " +
                    "Use ClothMapBuilder.newRow(...) to supply one."
                );
            }

            Function<Icon, Component> text = icon ->
                Component.literal(formatIcon(icon));

            DropdownMenuBuilder<Icon> dropdown = ConfigEntryBuilder.create()
                    .startDropdownMenu(
                            label,
                            new TopIconElement(
                                    current,
                                    IconDropdown::parseIcon,
                                    text,
                                    iconRenderer
                            ),
                            new IconCellCreator(text, iconRenderer)
                    )
                    .setDefaultValue(current)
                    .setSelections(suggestions)
                    .setSuggestionMode(true)
                    .setSaveConsumer(save);

            return dropdown.build();
        };
    }

    private static Icon parseIcon(String raw) {
        return WheelClientConfig.parseIcon(raw);
    }

    public static String formatIcon(Icon icon) {
        return WheelClientConfig.formatIcon(icon);
    }

    private static void renderDefault(GuiGraphicsExtractor graphics, Icon icon, int x, int y) {
        if (icon instanceof Icon.Item item) {
            graphics.item(item.stack(), x, y);
            return;
        }

        if (icon instanceof Icon.Sprite sprite) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, sprite.fullPath(), x, y, 0f, 0f, 16, 16, 16, 16);
        }
    }

    private static final class IconCellCreator extends DropdownBoxEntry.DefaultSelectionCellCreator<Icon> {

        private final IconRenderer iconRenderer;

        private IconCellCreator(Function<Icon, Component> toTextFunction, IconRenderer iconRenderer) {
            super(toTextFunction);
            this.iconRenderer = iconRenderer;
        }

        @Override
        public DropdownBoxEntry.SelectionCellElement<Icon> create(Icon selection) {
            return new DropdownBoxEntry.DefaultSelectionCellElement<>(selection, toTextFunction) {
                @Override
                public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                               int x, int y, int width, int height, float delta) {
                    rendering = true;

                    this.x = x;
                    this.y = y;
                    this.width = width;
                    this.height = height;

                    boolean hovered =
                            mouseX >= x &&
                                    mouseX <= x + width &&
                                    mouseY >= y &&
                                    mouseY <= y + height;

                    if (hovered) {
                        graphics.fill(
                                x + 1,
                                y + 1,
                                x + width - 1,
                                y + height - 1,
                                -15132391
                        );
                    }

                    graphics.text(Minecraft.getInstance().font,
                            toTextFunction.apply(r),
                            x + 6 + 18,
                            y + 6,
                            hovered ? 16777215 : 8947848,
                            false);

                    iconRenderer.render(graphics, r, x + 4, y + 2);
                }
            };
        }

        @Override
        public int getCellHeight() {
            return 20;
        }

        @Override
        public int getDropBoxMaxHeight() {
            return 20 * 7;
        }
    }

    private static final class TopIconElement
        extends DropdownBoxEntry.DefaultSelectionTopCellElement<Icon> {

        private final IconRenderer iconRenderer;

        private TopIconElement(
            Icon value,
            Function<String, Icon> toObjectFunction,
            Function<Icon, Component> toTextFunction,
            IconRenderer iconRenderer
        ) {
            super(value, toObjectFunction, toTextFunction);
            this.iconRenderer = iconRenderer;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                       int x, int y, int width, int height, float delta) {
            textFieldWidget.setX(x + 4);
            textFieldWidget.setY(y + 6);
            textFieldWidget.setWidth(width - 4 - 20);
            textFieldWidget.setEditable(getParent().isEditable());
            textFieldWidget.setTextColor(getPreferredTextColor());
            textFieldWidget.extractWidgetRenderState(graphics, mouseX, mouseY, delta);

            iconRenderer.render(
                    graphics,
                    getValue(),
                    x + width - 18,
                    y + 2
            );
        }
    }
}
