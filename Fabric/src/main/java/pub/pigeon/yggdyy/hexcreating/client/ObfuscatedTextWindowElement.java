package pub.pigeon.yggdyy.hexcreating.client;

import com.zurrtum.create.catnip.theme.Color;
import com.zurrtum.create.client.catnip.gui.element.BoxElement;
import com.zurrtum.create.client.catnip.gui.element.RenderElement;
import com.zurrtum.create.client.ponder.api.PonderPalette;
import com.zurrtum.create.client.ponder.foundation.PonderScene;
import com.zurrtum.create.client.ponder.foundation.element.TextWindowElement;
import com.zurrtum.create.client.ponder.foundation.ui.PonderUI;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.List;

/**
 * 用原版 {@link ChatFormatting#OBFUSCATED}（§k）样式绘制字幕的 Ponder 文本窗。
 * 原版 TextWindowElement 在渲染时会用 getString() 丢掉全部样式并把文本缓存一次，
 * 导致既无法闪动也解析不了 §k；这里沿用它的背景框与定位布局，只把每行交给原版 Font 按混淆样式渲染。
 */
public final class ObfuscatedTextWindowElement extends TextWindowElement {
    private final String content;

    public ObfuscatedTextWindowElement(String content) {
        this.content = content == null ? "" : content;
    }

    @Override
    public void render(PonderScene scene, PonderUI ui, GuiGraphicsExtractor graphics, float partialTicks, float alpha) {
        if (alpha < 0.0625f) {
            return;
        }
        int uiWidth = readInt(ui, "width", 400);
        int uiHeight = readInt(ui, "height", 300);
        PonderScene.SceneTransform transform = scene.getTransform();
        Vec3 point = (Vec3) readField(this, "vec", null);
        Vec2 screenPoint = point != null
            ? transform.sceneToScreen(point, partialTicks)
            : new Vec2(uiWidth / 2f, (uiHeight - 200) / 2f + readInt(this, "y", 0) + 8f);
        boolean settled = transform.xRotation.settled() && transform.yRotation.settled();
        float targetY = settled ? (int) screenPoint.y : screenPoint.y;

        float offsetFactor = (uiHeight / 2f - screenPoint.y - 10.0f) / 100.0f;
        float boxX = uiWidth * Mth.lerp(offsetFactor * offsetFactor, 0.75f, 0.625f);
        if (readBool(this, "nearScene", false)) {
            boxX = Math.min(boxX, screenPoint.x + 50.0f);
        }
        if (settled) {
            boxX = (int) boxX;
        }

        int maxTextWidth = (int) Math.min(uiWidth - boxX, 180.0f);
        Font font = ui.getFontRenderer();
        List<FormattedText> lines = font.getSplitter().splitLines(Component.literal(content), maxTextWidth, Style.EMPTY);
        int textWidth = 0;
        for (FormattedText line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int boxHeight = font.wordWrapHeight(Component.literal(content), textWidth);

        PonderPalette palette = (PonderPalette) readField(this, "palette", PonderPalette.WHITE);
        Color textColor = palette.getColorObject().mixWith(new Color(-35), 0.5f).setImmutable();
        Color stemColor = new Color(-11974327);

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(0.0f, targetY);
        RenderElement box = new BoxElement()
            .withBackground(PonderUI.BACKGROUND_FLAT)
            .gradientBorder(COLOR_WINDOW_BORDER)
            .at(boxX - 10.0f, -3.0f, -101.0f)
            .withBounds(textWidth, boxHeight - 1);
        box.render(graphics);

        if (point != null) {
            pose.pushMatrix();
            pose.translate(screenPoint.x, 0.0f);
            pose.scale((float) ((boxX - screenPoint.x) * alpha), 1.0f);
            graphics.fillGradient(0, 0, 1, 1, textColor.getRGB(), textColor.getRGB());
            graphics.fillGradient(0, 1, 1, 2, stemColor.getRGB(), stemColor.getRGB());
            pose.popMatrix();
        }

        for (int i = 0; i < lines.size(); i++) {
            Component obfuscatedLine = Component.literal(lines.get(i).getString())
                .withStyle(ChatFormatting.OBFUSCATED);
            graphics.text(font, obfuscatedLine, (int) (boxX - 10.0f), 3 + 9 * i,
                textColor.scaleAlphaForText(alpha).getRGB(), false);
        }
        pose.popMatrix();
    }

    private static Object readField(Object target, String name, Object fallback) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return fallback;
    }

    private static int readInt(Object target, String name, int fallback) {
        Object value = readField(target, name, null);
        return value instanceof Number n ? n.intValue() : fallback;
    }

    private static boolean readBool(Object target, String name, boolean fallback) {
        Object value = readField(target, name, null);
        return value instanceof Boolean b ? b : fallback;
    }
}
