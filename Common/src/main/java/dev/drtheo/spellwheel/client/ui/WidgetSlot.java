package dev.drtheo.spellwheel.client.ui;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

public enum WidgetSlot implements StringRepresentable {

    // Angles in degrees, 0 = top, clockwise. Each sector is 45° wide, centered on the cardinal/diagonal.
    TOP_LEFT(-21-32, -21-32, -8, -8, 292.5f, 337.5f),
    TOP(-32/2, -21-32-5, 0, -8, 337.5f, 382.5f), // wraps around 0; handled in angle range checks
    TOP_RIGHT(21, -21-32, 8, -8, 22.5f,  67.5f),

    LEFT(-21-32-5, -32/2, -8, 0, 247.5f, 292.5f),
    RIGHT(21+5, -32/2, 8, 0, 67.5f,  112.5f),

    BOTTOM_LEFT(-21-32, 21, -8, 8, 202.5f, 247.5f),
    BOTTOM(-32/2, 21+5, 0, 8, 157.5f, 202.5f),
    BOTTOM_RIGHT(21, 21, 8, 8, 112.5f, 157.5f);

    public static final WidgetSlot[] VALUES = WidgetSlot.values();

    final int x;
    final int y;
    final int xOffset;
    final int yOffset;

    final float startAngle;
    final float endAngle;

    WidgetSlot(int x, int y, int xOffset, int yOffset, float startAngle, float endAngle) {
        this.x = x;
        this.y = y;
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        this.startAngle = startAngle;
        this.endAngle = endAngle;
    }

    public int getX(int width) {
        return width / 2 + x;
    }

    public int getY(int height) {
        return height / 2 + y;
    }

    public int getHalfX(int width) {
        return (width + x) / 2;
    }

    public int getHalfY(int height) {
        return (height + y) / 2;
    }

    public int getXOffset() {
        return xOffset;
    }

    public int getYOffset() {
        return yOffset;
    }

    public float getStartAngle() {
        return startAngle;
    }

    public float getEndAngle() {
        return endAngle;
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.toString().toLowerCase();
    }
}
