package dev.hexspoon.client;

import dev.hexspoon.attributes.HexSpoonAttributes;
import dev.hexspoon.network.MsgSanitySyncS2C;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * 屏幕右侧的理智条与低理智屏幕边缘暗角、彩蛋提示字幕渲染。
 * <p>
 * 全部表现参数均来自服务端同步包快照（{@link SanityClientState}），不读本地 server.json。
 */
public final class SanityHud {
    private SanityHud() {}

    private static final int COLOR_CLEAR = rgb(0x8D, 0x6A, 0xCC);
    private static final int COLOR_SHAKEN = rgb(0xCE, 0xA0, 0x5A);
    private static final int COLOR_FRACTURED = rgb(0xC4, 0x4E, 0x58);
    private static final int COLOR_BREACH_A = rgb(0x54, 0x39, 0x8A);
    private static final int COLOR_BREACH_B = rgb(0x1B, 0x12, 0x35);

    private static int rgb(int r, int g, int b) {
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int argb(int a, int r, int g, int b) {
        return (clamp(a, 0, 255) << 24) | (clamp(r, 0, 255) << 16) | (clamp(g, 0, 255) << 8) | clamp(b, 0, 255);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (!SanityClientState.isConnected() || !SanityClientState.isEnabled() || !SanityClientState.isHudEnabled()) {
            return;
        }
        if (mc.options.hideGui) {
            return;
        }
        boolean creativeLike = mc.player.isCreative() || mc.player.isSpectator();
        if (creativeLike && !SanityClientState.isHudShowInCreative()) {
            // 仍允许低理智边缘暗角与字幕在非创造时显示；创造模式直接不显示理智条
            renderBanner(graphics, mc);
            return;
        }

        // 理智值与上限直接读原版属性（服务端自动同步，含属性修饰符影响）
        double max = Math.max(1.0, mc.player.getAttributeValue(
            HexSpoonAttributes.holder(HexSpoonAttributes.SANITY_MAX)));
        double target = Math.max(0.0, Math.min(max, mc.player.getAttributeValue(
            HexSpoonAttributes.holder(HexSpoonAttributes.SANITY))));

        // 平滑显示值
        double displayed = SanityClientState.getDisplayedSanity();
        double diff = target - displayed;
        if (Math.abs(diff) > 20.0) {
            displayed = target;
        } else if (Math.abs(diff) < 0.05) {
            displayed = target;
        } else {
            displayed = displayed + diff * 0.2;
        }
        SanityClientState.setDisplayedSanity(displayed);

        double fraction = Math.max(0.0, Math.min(1.0, displayed / max));
        long lockRemMs = SanityClientState.getLockRemainingMs();
        boolean breachFlash = lockRemMs > 0;

        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int barW = Math.max(4, Math.min(32, SanityClientState.getHudBarWidth()));
        int barL = Math.max(24, Math.min(256, SanityClientState.getHudBarLength()));
        int dx = SanityClientState.getHudOffsetX();
        int dy = SanityClientState.getHudOffsetY();
        int x = w - 12 - barW + dx;
        int y;
        switch (SanityClientState.getAnchorOrdinal()) {
            case 1 -> y = h - barL - 54 + dy;
            case 2 -> y = 54 + dy;
            default -> y = (h - barL) / 2 + dy;
        }

        // 外框与底槽
        graphics.fill(x, y, x + barW, y + barL, argb(200, 20, 16, 34));
        graphics.fill(x + 1, y + 1, x + barW - 1, y + barL - 1, argb(150, 40, 32, 64));

        // 屏障护盾描边与右侧耐久细条
        float shieldFrac = SanityClientState.getShieldDurabilityFraction();
        if (SanityClientState.getShieldRemainingMs() > 0L) {
            int pulse = (int) Math.round((150.0 + 100.0 * shieldFrac) * (0.85 + 0.15 * Math.sin(
                (System.currentTimeMillis() % 1200L) / 1200.0 * Math.PI * 2.0)));
            int shieldColor = argb(Math.min(255, pulse), 0x7F, 0xE8, 0xFF);
            graphics.fill(x - 2, y - 2, x + barW + 2, y, shieldColor);
            graphics.fill(x - 2, y + barL, x + barW + 2, y + barL + 2, shieldColor);
            graphics.fill(x - 2, y, x, y + barL, shieldColor);
            graphics.fill(x + barW, y, x + barW + 2, y + barL, shieldColor);

            int durLen = (int) Math.round(barL * shieldFrac);
            if (durLen > 0) {
                graphics.fill(x + barW + 3, y + barL - durLen, x + barW + 5, y + barL, argb(230, 0x7F, 0xE8, 0xFF));
            }
        }

        // 阶段颜色（连续插值）
        int fillColor;
        if (breachFlash) {
            boolean on = ((System.currentTimeMillis() / 125L) % 2L == 0L);
            fillColor = on ? COLOR_BREACH_A : COLOR_BREACH_B;
        } else if (fraction >= 0.70) {
            fillColor = COLOR_CLEAR;
        } else if (fraction >= 0.40) {
            fillColor = lerpColor(COLOR_SHAKEN, COLOR_CLEAR, (float) ((fraction - 0.40) / 0.30));
        } else {
            fillColor = lerpColor(COLOR_FRACTURED, COLOR_SHAKEN, (float) (fraction / 0.40));
        }

        int innerW = barW - 2;
        int innerL = barL - 2;
        int fillLen = (int) Math.round(innerL * fraction);
        if (fillLen > 0) {
            int fillY = y + 1 + innerL - fillLen;
            // 易感期：理智条脉动
            if (SanityClientState.isVulnerable()) {
                int pulse = (int) Math.round(150.0 + 90.0 * Math.sin(
                    (System.currentTimeMillis() % 700L) / 700.0 * Math.PI * 2.0));
                int baseA = (fillColor >>> 24) & 0xFF;
                int r = (fillColor >> 16) & 0xFF;
                int g = (fillColor >> 8) & 0xFF;
                int b = fillColor & 0xFF;
                fillColor = argb(Math.max(baseA, pulse), r, g, b);
            }
            graphics.fill(x + 1, fillY, x + 1 + innerW, y + 1 + innerL, fillColor);
            // 顶部高光，模拟紫晶切面
            graphics.fill(x + 1, fillY, x + 1 + innerW, fillY + 1, argb(120, 255, 255, 255));
        }

        // 数值文本
        if (SanityClientState.isHudShowNumber()) {
            String text;
            if (breachFlash) {
                text = String.format("%.0fs", lockRemMs / 1000.0);
            } else if (SanityClientState.getNumberFormatOrdinal() == 1) {
                text = Math.round(fraction * 100.0) + "%";
            } else {
                text = String.valueOf(Math.round(displayed));
            }
            int textW = mc.font.width(text);
            int textX = x - 4 - textW;
            int textY = y + (barL - 8) / 2;
            graphics.fill(textX - 2, textY - 2, textX + textW + 2, textY + 10, argb(110, 16, 12, 28));
            int textColor = breachFlash ? 0xFFE8DCFF : 0xFFEDE6FF;
            graphics.text(mc.font, text, textX, textY, textColor, true);
        }

        // 燃思状态柱与标签
        long burnMs = SanityClientState.getBurnRemainingMs();
        if (burnMs > 0L) {
            graphics.fill(x + barW + 7, y, x + barW + 9, y + barL, argb(200, 0xE8, 0xB4, 0x4A));
            String label = Component.translatable("hexspoon.hud.burn_short").getString()
                + " " + String.format("%.0fs", burnMs / 1000.0);
            drawStatusPill(graphics, mc, label, x + barW / 2, y - 12, 0xFFE8B44A);
        }

        // 心流状态标签
        long flowMs = SanityClientState.getFlowRemainingMs();
        if (flowMs > 0L) {
            String label = Component.translatable("hexspoon.hud.flow_short").getString()
                + " " + String.format("%.0fs", flowMs / 1000.0);
            int pillY = burnMs > 0L ? y - 23 : y - 12;
            drawStatusPill(graphics, mc, label, x + barW / 2, pillY, 0xFFF3D27A);
        }

        // 低理智屏幕边缘暗角
        renderVignette(graphics, w, h, fraction, lockRemMs > 0);

        // 彩蛋提示字幕
        renderBanner(graphics, mc);
    }

    private static void drawStatusPill(GuiGraphicsExtractor graphics, Minecraft mc, String text,
                                       int centerX, int y, int color) {
        int tw = mc.font.width(text);
        int tx = centerX - tw / 2;
        graphics.fill(tx - 2, y - 2, tx + tw + 2, y + 10, argb(150, 22, 14, 36));
        graphics.text(mc.font, text, tx, y, color, true);
    }

    private static void renderVignette(GuiGraphicsExtractor graphics, int w, int h, double fraction, boolean locked) {
        float intensity = SanityClientState.getVisualIntensity();
        if (intensity <= 0f) {
            return;
        }
        double severity;
        if (fraction >= 0.40) {
            if (!locked) {
                return;
            }
            severity = 1.0;
        } else {
            severity = Math.max(0.0, Math.min(1.0, (0.40 - fraction) / 0.40));
        }
        double breath = 0.75 + 0.25 * Math.sin((System.currentTimeMillis() % 8000L) / 8000.0 * Math.PI * 2.0);
        double baseAlpha = severity * 70.0 * intensity * breath;
        if (locked) {
            baseAlpha = Math.max(baseAlpha, 45.0 * intensity);
        }
        int maxAlpha = (int) Math.round(Math.min(70.0, baseAlpha));
        if (maxAlpha <= 0) {
            return;
        }
        for (int layer = 0; layer < 4; layer++) {
            int alpha = maxAlpha * (4 - layer) / 4;
            if (alpha <= 0) {
                continue;
            }
            int color = argb(alpha, 40, 16, 60);
            int t = 6;
            int from = layer * t;
            int to = (layer + 1) * t;
            graphics.fill(from, from, w - from, to, color);
            graphics.fill(from, h - to, w - from, h - from, color);
            graphics.fill(from, from, to, h - from, color);
            graphics.fill(w - to, from, w - from, h - from, color);
        }
    }

    private static void renderBanner(GuiGraphicsExtractor graphics, Minecraft mc) {
        int kind = SanityClientState.getActiveBannerKind();
        if (kind == MsgSanitySyncS2C.BANNER_NONE) {
            return;
        }
        long now = System.currentTimeMillis();
        long remMs = SanityClientState.getBannerShowUntilMs() - now;
        if (remMs <= 0L) {
            return;
        }
        String key = switch (kind) {
            case MsgSanitySyncS2C.BANNER_BREACH -> "hexspoon.message.sanity.breach";
            case MsgSanitySyncS2C.BANNER_COLOUR -> "hexspoon.message.sanity.colour";
            case MsgSanitySyncS2C.BANNER_FRACTURE -> "hexspoon.message.sanity.fracture";
            case MsgSanitySyncS2C.BANNER_DREAM_1 -> "hexspoon.message.sanity.dream.1";
            case MsgSanitySyncS2C.BANNER_DREAM_2 -> "hexspoon.message.sanity.dream.2";
            case MsgSanitySyncS2C.BANNER_DREAM_3 -> "hexspoon.message.sanity.dream.3";
            default -> null;
        };
        if (key == null) {
            return;
        }
        Component text = Component.translatable(key).withStyle(ChatFormatting.ITALIC);
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int maxWidth = Math.max(60, w - 80);
        int alpha = remMs < 1000L ? (int) Math.max(0L, 255L * remMs / 1000L) : 230;
        int textColor = argb(alpha, 235, 230, 255);

        List<FormattedCharSequence> lines = mc.font.split(text, maxWidth);
        int lineHeight = 10;
        int totalHeight = Math.max(lineHeight, lines.size() * lineHeight);
        int baseY = h / 2 + 38 - (totalHeight - lineHeight) / 2;

        int maxLineWidth = 0;
        for (FormattedCharSequence line : lines) {
            maxLineWidth = Math.max(maxLineWidth, mc.font.width(line));
        }
        int bgLeft = (w - maxLineWidth) / 2 - 4;
        int bgRight = (w + maxLineWidth) / 2 + 4;
        int bgTop = baseY - 4;
        int bgBottom = baseY + totalHeight + 2;
        graphics.fill(bgLeft, bgTop, bgRight, bgBottom, argb((int) (alpha * 0.45), 16, 12, 28));

        int y = baseY;
        for (FormattedCharSequence line : lines) {
            int lineW = mc.font.width(line);
            int x = (w - lineW) / 2;
            graphics.text(mc.font, line, x, y, textColor, true);
            y += lineHeight;
        }
    }
}
