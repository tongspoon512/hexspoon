package dev.drtheo.spellwheel.client.ui.util;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public interface Icon {

    void render(GuiGraphicsExtractor graphics, int x, int y);

    String getType();

    record Sprite(Identifier path) implements Icon {

        /**
         * 统一使用短路径规范：path 不含 {@code textures/} 前缀与 {@code .png} 后缀。
         * 同时兼容旧配置里的完整路径，避免重复拼接。
         */
        public static Sprite fromShort(Identifier path) {
            String p = path.getPath();
            if (p.startsWith("textures/")) {
                p = p.substring("textures/".length());
            }
            if (p.endsWith(".png")) {
                p = p.substring(0, p.length() - 4);
            }
            return new Sprite(Identifier.fromNamespaceAndPath(path.getNamespace(), p));
        }

        public Identifier fullPath() {
            return path.withPath(p -> "textures/" + p + ".png");
        }

        @Override
        public void render(GuiGraphicsExtractor graphics, int x, int y) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, fullPath(), x, y, 0f, 0f, 16, 16, 16, 16);
        }

        @Override
        public String getType() {
            return "sprite";
        }
    }

    record Item(ItemStack stack) implements Icon {

        public Item(net.minecraft.world.item.Item item) {
            this(new ItemStack(item));
        }

        @Override
        public void render(GuiGraphicsExtractor graphics, int x, int y) {
            graphics.item(stack, x, y);
        }

        @Override
        public String getType() {
            return "item";
        }
    }
}
