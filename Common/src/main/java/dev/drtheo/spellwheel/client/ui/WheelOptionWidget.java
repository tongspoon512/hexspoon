package dev.drtheo.spellwheel.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public class WheelOptionWidget extends AbstractWheelOptionWidget {

    private final int xOffset;
    private final int yOffset;
    private float animationProgress;

    protected WheelOptionWidget(int x, int y, Widget widget, int xOffset, int yOffset, int size, float anim, boolean hasIcon) {
        super(x + (32 - size) / 2, y + (32 - size) / 2, size, size, widget, hasIcon);

        this.xOffset = xOffset;
        this.yOffset = yOffset;

        this.animationProgress = anim;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var matrices = graphics.pose();
        matrices.pushMatrix();

        //if (animationProgress < 1) animationProgress += (float) 0.25 * delta;
        matrices.translate(xOffset * animationProgress, yOffset * animationProgress);
        isHovered = isMouseOver(mouseX, mouseY);
        renderButton(graphics);
        matrices.popMatrix();
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        float xOff = xOffset * animationProgress;
        float yOff = yOffset * animationProgress;
        return this.active && this.visible
                && mouseX >= (double) this.getX() + xOff
                && mouseY >= (double) this.getY() + yOff
                && mouseX < (double) (this.getX() + this.width + xOff)
                && mouseY < (double) (this.getY() + this.height + yOff);
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY);
    }

    protected void renderButton(GuiGraphicsExtractor graphics) {
        boolean displayHovered = isHovered() && widget.actions() != null;
        int color = (180 << 24) | (displayHovered ? widget.hoverColor() : widget.currentColor());

        int x = getX();
        int y = getY();
        int contentX = x + (width - 16) / 2;
        int contentY = y + (height - 16) / 2;

        graphics.fill(x, y, x + width, y + height, color);

        if (!hasIcon) return;

        widget.preview().render(graphics, contentX, contentY);
    }
}
