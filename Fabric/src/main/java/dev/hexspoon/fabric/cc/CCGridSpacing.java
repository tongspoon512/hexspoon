package dev.hexspoon.fabric.cc;

import dev.hexspoon.grid.GridSpacingState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.ladysnake.cca.api.v3.component.Component;

/**
 * 玩家个人的咒术网格间距，随玩家数据保存在各自存档中。
 */
public class CCGridSpacing implements Component {
    private static final String TAG_SPACING = "gridSpacing";

    private double spacing = GridSpacingState.DEFAULT;

    public CCGridSpacing(Player owner) {
    }

    public double getSpacing() {
        return this.spacing;
    }

    public void setSpacing(double spacing) {
        this.spacing = sanitize(spacing);
    }

    private static double sanitize(double value) {
        return Double.isFinite(value) ? Mth.clamp(value, GridSpacingState.MIN, GridSpacingState.MAX)
            : GridSpacingState.DEFAULT;
    }

    @Override
    public void readData(ValueInput input) {
        this.spacing = sanitize(input.getDoubleOr(TAG_SPACING, GridSpacingState.DEFAULT));
    }

    @Override
    public void writeData(ValueOutput output) {
        output.putDouble(TAG_SPACING, this.spacing);
    }
}
