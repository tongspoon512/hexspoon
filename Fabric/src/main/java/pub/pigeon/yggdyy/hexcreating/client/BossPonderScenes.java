package pub.pigeon.yggdyy.hexcreating.client;

import com.zurrtum.create.client.ponder.api.PonderPalette;
import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import com.zurrtum.create.client.ponder.foundation.instruction.TextInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 思维之匙的 Ponder 场景：坏掉的幻灯片 + 乱码字幕，看到最后一幕时通知客户端发送召唤判定包。
 */
public final class BossPonderScenes {
    private static final String SCENE_ID = "overthinking";

    private BossPonderScenes() {
    }

    public static void overthinking(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(SCENE_ID, HexPonderUtils.tr(SCENE_ID, "title"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos center = new BlockPos(2, 1, 2);
        scene.world().setBlock(center, Blocks.SCULK_CATALYST.defaultBlockState(), false);
        scene.world().setBlock(center.below(), Blocks.BUDDING_AMETHYST.defaultBlockState(), false);
        scene.world().setBlock(center.north(), Blocks.SCULK.defaultBlockState(), false);
        scene.world().setBlock(center.east(), Blocks.OBSIDIAN.defaultBlockState(), false);
        scene.world().setBlock(center.south(), Blocks.AMETHYST_CLUSTER.defaultBlockState(), false);
        scene.world().setBlock(center.west(), Blocks.END_ROD.defaultBlockState(), false);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 2, 3), Direction.DOWN);
        scene.idle(10);

        // 第 0 幕：看到关键帧
        showStep(scene, util, 0, center, 90);
        scene.idle(10);

        BlockState[] glitchStates = {
            Blocks.SCULK_CATALYST.defaultBlockState(),
            Blocks.AMETHYST_CLUSTER.defaultBlockState(),
            Blocks.SCULK.defaultBlockState(),
            Blocks.OBSIDIAN.defaultBlockState(),
            Blocks.BUDDING_AMETHYST.defaultBlockState(),
            Blocks.END_ROD.defaultBlockState()
        };
        int[] durations = {80, 80, 80, 90, 100, 110};
        for (int step = 1; step <= 6; step++) {
            int duration = durations[step - 1];
            int swaps = Math.max(1, duration / 5);
            for (int s = 0; s < swaps; s++) {
                int a = (step * 7 + s * 3) % glitchStates.length;
                int b = (a + 1 + (s % 3)) % glitchStates.length;
                scene.world().setBlock(center, glitchStates[a], false);
                scene.world().setBlock(center.north(), glitchStates[b], false);
                scene.world().setBlock(center.east(), glitchStates[(a + 2) % glitchStates.length], false);
                scene.world().setBlock(center.south(), glitchStates[(b + 2) % glitchStates.length], false);
                scene.idle(5);
            }
            showStep(scene, util, step, center, duration + 30);
            scene.effects().emitParticles(Vec3.atCenterOf(center).add(0, 0.4, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.SCULK_SOUL, new Vec3(0.0, 0.1, 0.0)),
                1.0f, 10);
            scene.effects().emitParticles(Vec3.atCenterOf(center).add(0, 0.4, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.REVERSE_PORTAL, new Vec3(0.0, 0.15, 0.0)),
                1.0f, 12);
            scene.rotateCameraY(step % 2 == 0 ? 8.0f : -8.0f);
            scene.idle(10);
        }

        // 最后一幕：黑曜石/紫水晶围成环，中心升起紫水晶簇
        BlockState[] ring = {
            Blocks.OBSIDIAN.defaultBlockState(),
            Blocks.AMETHYST_BLOCK.defaultBlockState(),
            Blocks.SCULK.defaultBlockState(),
            Blocks.AMETHYST_CLUSTER.defaultBlockState()
        };
        int ringIndex = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                scene.world().setBlock(center.offset(dx, 0, dz), ring[ringIndex % ring.length], false);
                ringIndex++;
            }
        }
        scene.world().setBlock(center.below(), Blocks.BUDDING_AMETHYST.defaultBlockState(), false);
        scene.world().setBlock(center, Blocks.AMETHYST_CLUSTER.defaultBlockState(), false);
        scene.effects().emitParticles(Vec3.atCenterOf(center).add(0, 1.0, 0),
            scene.effects().simpleParticleEmitter(ParticleTypes.PORTAL, new Vec3(0.0, 0.1, 0.0)),
            1.0f, 20);
        scene.effects().emitParticles(Vec3.atCenterOf(center).add(0, 1.0, 0),
            scene.effects().simpleParticleEmitter(ParticleTypes.SCULK_SOUL, new Vec3(0.0, 0.12, 0.0)),
            1.0f, 16);
        scene.rotateCameraY(-15.0f);
        showStep(scene, util, 7, center, 120);

        scene.addInstruction(ps -> HexCreatingBossPonderClient.notifyFinaleReached());
        scene.markAsFinished();
    }

    private static void showStep(SceneBuilder scene, SceneBuildingUtil util, int index, BlockPos pos, int duration) {
        // 使用原版 OBFUSCATED 样式绘制整幕乱码字幕，由原版字体渲染器逐帧替换为随机闪动字符。
        ObfuscatedTextWindowElement element =
            new ObfuscatedTextWindowElement(HexPonderUtils.tr(SCENE_ID, "text." + index));
        element.builder(scene.getScene())
            .pointAt(util.vector().blockSurface(pos, Direction.UP))
            .placeNearTarget()
            .colored(PonderPalette.WHITE);
        scene.addInstruction(new TextInstruction(element, duration));
    }
}
