package dev.hexspoon.grid;

import dev.hexspoon.api.HexSpoonConfig;

/**
 * 咒术网格间距的取值常量；实际数值保存在原版属性 {@code hexspoon:grid_spacing} 中。
 */
public final class GridSpacingState {
    public static final double MIN = 0.5;
    public static final double MAX = 2.0;
    public static final double DEFAULT = HexSpoonConfig.DEFAULT_GRID_SPACING;

    private GridSpacingState() {
    }
}
