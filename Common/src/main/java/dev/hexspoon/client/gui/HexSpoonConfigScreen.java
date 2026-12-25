package dev.hexspoon.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * 配置入口包装界面：分流到 HexSpoon 原有的 AutoConfig 界面与法术轮盘配置界面。
 */
public class HexSpoonConfigScreen extends Screen {

    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parent;
    private final Supplier<Screen> generalScreen;
    private final Supplier<Screen> wheelScreen;

    public HexSpoonConfigScreen(Screen parent, Supplier<Screen> generalScreen, Supplier<Screen> wheelScreen) {
        super(Component.translatable("gui.hexspoon.config.title"));
        this.parent = parent;
        this.generalScreen = generalScreen;
        this.wheelScreen = wheelScreen;
    }

    @Override
    protected void init() {
        int x = (width - BUTTON_WIDTH) / 2;
        int y = height / 2 - 24;

        addRenderableWidget(
                Button.builder(Component.translatable("gui.hexspoon.config.general"),
                                b -> minecraft.setScreen(generalScreen.get()))
                        .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                        .build()
        );

        addRenderableWidget(
                Button.builder(Component.translatable("gui.hexspoon.config.spell_wheel"),
                                b -> minecraft.setScreen(wheelScreen.get()))
                        .bounds(x, y + BUTTON_HEIGHT + 8, BUTTON_WIDTH, BUTTON_HEIGHT)
                        .build()
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 20, 0xFFFFFF);
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }
}
