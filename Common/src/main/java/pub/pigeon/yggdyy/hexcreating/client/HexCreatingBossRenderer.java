package pub.pigeon.yggdyy.hexcreating.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBoss;

/**
 * Boss 外观由骑乘其上的原版 Display 实体承载，本体渲染器不做任何绘制。
 */
public class HexCreatingBossRenderer extends EntityRenderer<HexCreatingBoss, EntityRenderState> {
    public HexCreatingBossRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }
}
