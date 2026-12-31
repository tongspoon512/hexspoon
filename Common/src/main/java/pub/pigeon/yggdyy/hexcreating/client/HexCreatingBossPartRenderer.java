package pub.pigeon.yggdyy.hexcreating.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossPart;

/**
 * Boss 多碰撞箱部件不可见，渲染器不做任何绘制。
 */
public class HexCreatingBossPartRenderer extends EntityRenderer<HexCreatingBossPart, EntityRenderState> {
    public HexCreatingBossPartRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }
}
