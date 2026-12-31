package pub.pigeon.yggdyy.hexcreating.client;

import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.lib.HexBlocks;
import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Port of the upstream PatternScenes1 to the Create 6 ponder API.
 * Every scene now draws the pattern it talks about, so no scene is left with a bare base plate.
 */
public final class PatternScenes1 {
    private static final Vec3 PATTERN_ORIGIN = new Vec3(3, 3, 0);
    private static final Vec3 PATTERN_X = new Vec3(-1, 0, 0);
    private static final Vec3 PATTERN_Y = new Vec3(0, 0.5 * Math.sqrt(2), 0.5 * Math.sqrt(2));

    private PatternScenes1() {
    }

    public static void introduction(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("pattern_introduction", HexPonderUtils.tr("pattern_introduction", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.rotateCameraY(35);
        scene.idle(20);
        HexPonderUtils.PatternDisplay patternTest = new HexPonderUtils.PatternDisplay(scene, util,
            PATTERN_ORIGIN, PATTERN_X, PATTERN_Y,
            HexPattern.fromAngles("qaq", HexDir.NORTH_EAST));
        patternTest.show(HexPonderUtils.A_LONG_TIME, 20);
    }

    public static void reset(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_introduction_reset");
        drawPattern(scene, util, "qaq", HexDir.NORTH_EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_introduction_reset", "text_1"));
        scene.idle(90);
    }

    public static void locateSelf(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_locate_self");
        drawPattern(scene, util, "qaq", HexDir.NORTH_EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_locate_self", "text_1"));
        scene.idle(90);
    }

    public static void locateBlock(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_locate_block");
        BlockPos target = new BlockPos(2, 1, 2);
        scene.world().setBlock(target, Blocks.AMETHYST_BLOCK.defaultBlockState(), false);
        scene.world().showSection(util.select().position(target), Direction.DOWN);
        drawPattern(scene, util, "wqaawdd", HexDir.EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_locate_block", "text_1"))
            .pointAt(util.vector().blockSurface(target, Direction.UP))
            .placeNearTarget();
        scene.idle(90);
    }

    public static void locateEntity(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_locate_entity");
        Vec3 villagerPos = new Vec3(1.5, 1, 1.5);
        scene.world().createEntity(world -> {
            Villager villager = new Villager(EntityType.VILLAGER, world);
            villager.setPos(villagerPos);
            return villager;
        });
        drawPattern(scene, util, "weaqa", HexDir.EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_locate_entity", "text_1"))
            .pointAt(villagerPos.add(0, 1, 0))
            .placeNearTarget();
        scene.idle(90);
    }

    public static void numberConstants(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_constants_number");
        drawPattern(scene, util, "qdwdq", HexDir.NORTH_EAST);
        scene.overlay().showText(70)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_constants_number", "text_1"));
        scene.idle(50);
        showIota(scene, util, new BlockPos(1, 1, 2), new DoubleIota(Math.PI), 80);
        showIota(scene, util, new BlockPos(1, 1, 4), new DoubleIota(Math.E), 80);
        scene.idle(90);
    }

    public static void vectorConstants(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_constants_vector");
        drawPattern(scene, util, "qqqqqea", HexDir.NORTH_WEST);
        scene.overlay().showText(70)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_constants_vector", "text_1"));
        scene.idle(50);
        showIota(scene, util, new BlockPos(1, 1, 1), new Vec3Iota(new Vec3(1, 0, 0)), 80);
        showIota(scene, util, new BlockPos(1, 1, 3), new Vec3Iota(new Vec3(0, 0, 1)), 80);
        scene.idle(90);
    }

    public static void booleanConstants(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_constants_boolean");
        drawPattern(scene, util, "aqae", HexDir.SOUTH_EAST);
        scene.overlay().showText(70)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_constants_boolean", "text_1"));
        scene.idle(50);
        showIota(scene, util, new BlockPos(1, 1, 2), new BooleanIota(true), 80);
        showIota(scene, util, new BlockPos(1, 1, 4), new BooleanIota(false), 80);
        scene.idle(90);
    }

    public static void calculate(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_calculate");
        showIota(scene, util, new BlockPos(1, 1, 1), new DoubleIota(1), 60);
        showIota(scene, util, new BlockPos(1, 1, 3), new DoubleIota(2), 60);
        scene.idle(40);
        drawPattern(scene, util, "waaw", HexDir.NORTH_EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_calculate", "text_1"));
        scene.idle(50);
        showIota(scene, util, new BlockPos(1, 1, 2), new DoubleIota(3), 80);
        scene.idle(90);
    }

    public static void edifyTreePattern(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_spell_edifytree");
        drawPattern(scene, util, "wqaqwd", HexDir.NORTH_EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_spell_edifytree", "text_1"));
        scene.idle(90);
    }

    public static void edifyTreePractice(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "pattern_spell_edifytree_practice");
        BlockPos saplingPos = new BlockPos(2, 1, 2);
        scene.world().setBlock(saplingPos, Blocks.OAK_SAPLING.defaultBlockState(), false);
        scene.world().showSection(util.select().position(saplingPos), Direction.DOWN);
        scene.idle(10);

        // 施法输入是树苗位置向量，而不是“对着树苗画图案”；展示树苗坐标对应的向量并绘制法术图案。
        showIota(scene, util, new BlockPos(0, 1, 1), new Vec3Iota(Vec3.atCenterOf(saplingPos)), 70);
        drawPattern(scene, util, "wqaqwd", HexDir.NORTH_EAST);
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_spell_edifytree_practice", "text_1"))
            .pointAt(util.vector().blockSurface(saplingPos, Direction.UP))
            .placeNearTarget();
        scene.idle(70);

        // 示例展示晶紫变种启迪树（晶紫启迪原木 + 晶紫启迪树叶，高而尖的树冠）；实际配色随机。
        for (int y = 1; y <= 6; y++) {
            scene.world().setBlock(new BlockPos(2, y, 2), HexBlocks.EDIFIED_LOG_AMETHYST.defaultBlockState(), false);
        }
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 2 && z == 2) {
                    continue;
                }
                scene.world().setBlock(new BlockPos(x, 5, z),
                    HexBlocks.AMETHYST_EDIFIED_LEAVES.defaultBlockState(), false);
            }
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            scene.world().setBlock(new BlockPos(2, 6, 2).relative(dir),
                HexBlocks.AMETHYST_EDIFIED_LEAVES.defaultBlockState(), false);
        }
        scene.world().setBlock(new BlockPos(2, 7, 2),
            HexBlocks.AMETHYST_EDIFIED_LEAVES.defaultBlockState(), false);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 7, 3), Direction.UP);
        scene.idle(40);

        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("pattern_spell_edifytree_practice", "text_2"))
            .pointAt(util.vector().blockSurface(new BlockPos(2, 6, 2), Direction.UP))
            .placeNearTarget();
        scene.idle(90);
    }

    private static void begin(SceneBuilder scene, String id) {
        scene.title(id, HexPonderUtils.tr(id, "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void drawPattern(SceneBuilder scene, SceneBuildingUtil util, String angles, HexDir dir) {
        new HexPonderUtils.PatternDisplay(scene, util, PATTERN_ORIGIN, PATTERN_X, PATTERN_Y,
            HexPattern.fromAngles(angles, dir))
            .show(HexPonderUtils.A_LONG_TIME, 8);
    }

    private static void showIota(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, Iota iota, int duration) {
        HexPonderUtils.IotaDisplay display = new HexPonderUtils.IotaDisplay(scene, util, iota);
        display.setPos(pos);
        display.showIota(duration);
    }
}
