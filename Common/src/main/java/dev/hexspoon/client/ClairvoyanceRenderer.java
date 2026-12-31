package dev.hexspoon.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.hexspoon.HexSpoon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 灵视的世界空间渲染：为紫水晶母岩与 64 格内的实体绘制紫色线框方框。
 * 管线关闭深度测试且不写深度，并在半透明粒子之后绘制，因此线框可穿透方块与粒子特效显示。
 * 26.1 的线段渲染必须显式设置 LineWidth（默认 0 不可见）。
 */
public final class ClairvoyanceRenderer {
    private ClairvoyanceRenderer() {}

    private static final int COLOR = 0xFFB56BFF;
    private static final float LINE_WIDTH = 2.5f;
    private static final double ENTITY_RADIUS = 64.0;

    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(HexSpoon.id("clairvoyance_lines"))
        .withVertexShader("core/rendertype_lines")
        .withFragmentShader("core/rendertype_lines")
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
        .withUniform("Fog", UniformType.UNIFORM_BUFFER)
        .withUniform("Globals", UniformType.UNIFORM_BUFFER)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withCull(false)
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.Mode.LINES)
        .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
        .build();

    // Fabric 端 RenderType.create 为包私有、NeoForge 端为 public，统一走反射创建以兼容双端
    private static final RenderType RENDER_TYPE = createRenderType();

    private static RenderType createRenderType() {
        RenderSetup setup = RenderSetup.builder(PIPELINE)
            .bufferSize(RenderType.BIG_BUFFER_SIZE)
            .createRenderSetup();
        try {
            var method = RenderType.class.getDeclaredMethod("create", String.class, RenderSetup.class);
            method.setAccessible(true);
            return (RenderType) method.invoke(null, "hexspoon_clairvoyance_lines", setup);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create clairvoyance render type", e);
        }
    }

    public static void render(PoseStack ps, MultiBufferSource.BufferSource bufferSource) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        List<BlockPos> positions = ClairvoyanceClientState.getPositions();
        boolean active = ClairvoyanceClientState.isActive();
        if (positions.isEmpty() && !active) {
            return;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack.Pose pose = ps.last();
        VertexConsumer buf = bufferSource.getBuffer(RENDER_TYPE);
        for (BlockPos pos : positions) {
            double x0 = pos.getX() - cam.x - 0.002;
            double y0 = pos.getY() - cam.y - 0.002;
            double z0 = pos.getZ() - cam.z - 0.002;
            double x1 = x0 + 1.004;
            double y1 = y0 + 1.004;
            double z1 = z0 + 1.004;
            box(buf, pose, x0, y0, z0, x1, y1, z1);
        }
        if (active) {
            // 实体方框直接在客户端按 64 格半径扫描，避免服务端实体查询与 ID 同步差异
            Vec3 playerPos = mc.player.position();
            double r2 = ENTITY_RADIUS * ENTITY_RADIUS;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity == mc.player || entity.isSpectator()
                    || entity.distanceToSqr(playerPos) > r2) {
                    continue;
                }
                AABB bb = entity.getBoundingBox().inflate(0.02);
                box(buf, pose,
                    bb.minX - cam.x, bb.minY - cam.y, bb.minZ - cam.z,
                    bb.maxX - cam.x, bb.maxY - cam.y, bb.maxZ - cam.z);
            }
        }
        bufferSource.endBatch(RENDER_TYPE);
    }

    private static void box(VertexConsumer buf, PoseStack.Pose pose,
        double x0, double y0, double z0, double x1, double y1, double z1) {
        // 12 条棱
        edge(buf, pose, x0, y0, z0, x1, y0, z0);
        edge(buf, pose, x1, y0, z0, x1, y0, z1);
        edge(buf, pose, x1, y0, z1, x0, y0, z1);
        edge(buf, pose, x0, y0, z1, x0, y0, z0);
        edge(buf, pose, x0, y1, z0, x1, y1, z0);
        edge(buf, pose, x1, y1, z0, x1, y1, z1);
        edge(buf, pose, x1, y1, z1, x0, y1, z1);
        edge(buf, pose, x0, y1, z1, x0, y1, z0);
        edge(buf, pose, x0, y0, z0, x0, y1, z0);
        edge(buf, pose, x1, y0, z0, x1, y1, z0);
        edge(buf, pose, x1, y0, z1, x1, y1, z1);
        edge(buf, pose, x0, y0, z1, x0, y1, z1);
    }

    private static void edge(VertexConsumer buf, PoseStack.Pose pose,
        double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) {
            return;
        }
        float nx = (float) (dx / len);
        float ny = (float) (dy / len);
        float nz = (float) (dz / len);
        buf.addVertex(pose, (float) ax, (float) ay, (float) az)
            .setColor(COLOR)
            .setNormal(pose, nx, ny, nz)
            .setLineWidth(LINE_WIDTH);
        buf.addVertex(pose, (float) bx, (float) by, (float) bz)
            .setColor(COLOR)
            .setNormal(pose, -nx, -ny, -nz)
            .setLineWidth(LINE_WIDTH);
    }
}
