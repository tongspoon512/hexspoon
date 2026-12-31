package pub.pigeon.yggdyy.hexcreating.client;

import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.GarbageIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.lib.HexItems;
import com.zurrtum.create.client.ponder.api.PonderPalette;
import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Port of the upstream HexIntroductionScenes to the Create 6 ponder API.
 */
public final class HexIntroductionScenes {
    public static final int A_LONG_TIME = HexPonderUtils.A_LONG_TIME;

    private HexIntroductionScenes() {
    }

    public static void hexcasting(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("hexcasting_introduction", HexPonderUtils.tr("hexcasting_introduction", "header"));
        scene.configureBasePlate(0, 0, 5);

        scene.world().showSection(util.select().layer(0), Direction.UP);
        // 只展示展台所在区域，避免把结构里用来撑大 bounds 的角落支撑块一起显示出来。
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 3), Direction.DOWN);

        BlockPos staffBase = util.grid().at(2, 1, 2);
        BlockPos amethystBase = util.grid().at(1, 1, 1);
        BlockPos lensBase = util.grid().at(1, 1, 3);
        BlockPos scrollBase = util.grid().at(3, 1, 3);
        BlockPos focusBase = util.grid().at(3, 1, 1);
        ItemStack staff = new ItemStack(HexItems.STAFF_EDIFIED);
        ItemStack amethyst = new ItemStack(HexItems.CHARGED_AMETHYST);
        ItemStack lens = new ItemStack(HexItems.SCRYING_LENS);
        ItemStack scroll = new ItemStack(HexItems.SCROLL_LARGE);
        ItemStack focus = new ItemStack(HexItems.FOCUS);

        // createItemEntity 不关闭重力且不禁拾取，掉落物会穿过展台或掉到底板下；改为无重力悬浮展示。
        createFloatingItem(scene, amethystBase, amethyst);
        scene.overlay().showText(100)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("hexcasting_introduction", "text_1"))
            .pointAt(util.vector().blockSurface(amethystBase, Direction.UP))
            .placeNearTarget();
        scene.idle(110);

        createFloatingItem(scene, staffBase, staff);
        scene.overlay().showText(40)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("hexcasting_introduction", "text_2"))
            .pointAt(util.vector().blockSurface(staffBase, Direction.UP))
            .placeNearTarget();
        scene.idle(50);

        createFloatingItem(scene, scrollBase, scroll);
        createFloatingItem(scene, lensBase, lens);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("hexcasting_introduction", "text_3"))
            .pointAt(util.vector().blockSurface(lensBase, Direction.UP))
            .placeNearTarget();
        scene.idle(70);

        createFloatingItem(scene, focusBase, focus);
        scene.overlay().showText(110)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("hexcasting_introduction", "text_4"))
            .pointAt(util.vector().blockSurface(focusBase, Direction.UP))
            .placeNearTarget();
        scene.idle(120);
    }

    private static void createFloatingItem(SceneBuilder scene, BlockPos base, ItemStack stack) {
        double x = base.getX() + 0.5;
        double y = base.getY() + 1.15;
        double z = base.getZ() + 0.5;
        scene.world().createEntity(world -> {
            ItemEntity item = new ItemEntity(world, x, y, z, stack);
            item.setNoGravity(true);
            item.setInvulnerable(true);
            item.setDeltaMovement(Vec3.ZERO);
            return item;
        });
    }

    public static void basicIotaEntity(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("basic_iota_entity", HexPonderUtils.tr("basic_iota_entity", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);

        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_1"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(80)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_2"))
            .attachKeyFrame();
        scene.idle(80);

        Vec3 boatPos = util.grid().at(0, 1, 0).getBottomCenter();
        Vec3 villagerPos = util.grid().at(0, 1, 3).getBottomCenter();
        Vec3 itemPos = util.grid().at(3, 1, 0).getBottomCenter();
        scene.world().createEntity(world -> {
            Boat boat = new Boat(EntityType.OAK_BOAT, world, () -> Items.OAK_BOAT);
            boat.setPos(boatPos);
            return boat;
        });
        scene.world().createEntity(world -> {
            Villager villager = new Villager(EntityType.VILLAGER, world);
            villager.setPos(villagerPos);
            return villager;
        });
        scene.world().createItemEntity(itemPos, Vec3.ZERO, new ItemStack(Items.AMETHYST_BLOCK));
        scene.idle(20);

        scene.overlay().showText(60).text(HexPonderUtils.tr("basic_iota_entity", "text_3"));
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_4"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .pointAt(boatPos)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_5"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .pointAt(villagerPos)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_6"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .pointAt(itemPos)
            .text(HexPonderUtils.tr("basic_iota_entity", "text_7"))
            .attachKeyFrame();
        scene.idle(60);
    }

    public static void basicIotaNumber(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("basic_iota_number", HexPonderUtils.tr("basic_iota_number", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        BlockPos iotaPos = util.grid().at(4, 1, 4);

        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_number", "text_1"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(130)
            .text(HexPonderUtils.tr("basic_iota_number", "text_2"))
            .attachKeyFrame();
        scene.idle(10);

        HexPonderUtils.IotaDisplay iotaDisplay1 = new HexPonderUtils.IotaDisplay(scene, util, new DoubleIota(1));
        HexPonderUtils.IotaDisplay iotaDisplay2 = new HexPonderUtils.IotaDisplay(scene, util, new DoubleIota(3.14));
        HexPonderUtils.IotaDisplay iotaDisplay3 = new HexPonderUtils.IotaDisplay(scene, util, new DoubleIota(-2.71));
        HexPonderUtils.IotaDisplay iotaDisplay4 = new HexPonderUtils.IotaDisplay(scene, util, new DoubleIota(114514));
        iotaDisplay1.setPos(iotaPos);
        iotaDisplay2.setPos(iotaPos.above());
        iotaDisplay3.setPos(iotaPos.west(2));
        iotaDisplay4.setPos(iotaPos.west(4));
        iotaDisplay1.showIota(120);
        scene.idle(30);
        iotaDisplay2.showIota(90);
        scene.idle(30);
        iotaDisplay3.showIota(60);
        scene.idle(30);
        iotaDisplay4.showIota(30);
        scene.idle(30);
    }

    public static void basicIotaVector(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("basic_iota_vector", HexPonderUtils.tr("basic_iota_vector", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        BlockPos iotaPos = util.grid().at(2, 1, 2);
        HexPonderUtils.IotaDisplay iotaDisplay =
            new HexPonderUtils.IotaDisplay(scene, util, new Vec3Iota(new Vec3(11, 45, 14)));
        iotaDisplay.setPos(iotaPos);

        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_vector", "text_1"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_vector", "text_2"))
            .attachKeyFrame();
        iotaDisplay.showIota(190);
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_vector", "text_3"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_vector", "text_4"))
            .attachKeyFrame();
        scene.idle(60);
    }

    public static void baseIotaBool(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("basic_iota_bool", HexPonderUtils.tr("basic_iota_bool", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        BlockPos iotaPos = util.grid().at(1, 1, 2);
        HexPonderUtils.IotaDisplay iotaDisplay1 =
            new HexPonderUtils.IotaDisplay(scene, util, new BooleanIota(false));
        HexPonderUtils.IotaDisplay iotaDisplay2 =
            new HexPonderUtils.IotaDisplay(scene, util, new BooleanIota(true));
        iotaDisplay1.setPos(iotaPos);
        iotaDisplay2.setPos(iotaPos);
        BlockPos lightPos = util.grid().at(3, 1, 2);

        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_bool", "text_1"))
            .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_bool", "text_2"))
            .attachKeyFrame();
        scene.idle(65);

        scene.world().setBlock(lightPos,
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false), false);
        scene.world().showSection(util.select().position(lightPos), Direction.DOWN);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_bool", "text_3"))
            .attachKeyFrame()
            .pointAt(util.vector().blockSurface(lightPos, Direction.UP))
            .placeNearTarget();
        iotaDisplay1.showIota(60);
        scene.idle(65);
        iotaDisplay1.hideIota();

        scene.world().setBlock(lightPos,
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), false);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("basic_iota_bool", "text_4"))
            .attachKeyFrame()
            .pointAt(util.vector().blockSurface(lightPos, Direction.UP))
            .placeNearTarget();
        iotaDisplay2.showIota(60);
        scene.idle(60);
    }

    public static void vector(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("vector", HexPonderUtils.tr("vector", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);

        // 底板占 y=0..1，地面高度为 y=1；坐标系整体抬高 1 格，避免轴线埋在底板方块里。
        scene.overlay().showText(50)
            .text(HexPonderUtils.tr("vector", "text_1"))
            .attachKeyFrame();
        scene.idle(55);
        scene.overlay().showText(70)
            .text(HexPonderUtils.tr("vector", "text_2"));
        scene.idle(75);

        HexPonderUtils.ArrowDisplay xAxis = new HexPonderUtils.ArrowDisplay(scene);
        HexPonderUtils.ArrowDisplay yAxis = new HexPonderUtils.ArrowDisplay(scene);
        HexPonderUtils.ArrowDisplay zAxis = new HexPonderUtils.ArrowDisplay(scene);
        xAxis.start(new Vec3(0.1, 1, 0)).end(new Vec3(6, 1, 0)).color(PonderPalette.RED, PonderPalette.RED).size(0.5);
        yAxis.start(new Vec3(0, 1.1, 0)).end(new Vec3(0, 7, 0)).color(PonderPalette.GREEN, PonderPalette.GREEN).size(0.5);
        zAxis.start(new Vec3(0, 1, 0.1)).end(new Vec3(0, 1, 6)).color(PonderPalette.BLUE, PonderPalette.BLUE).size(0.5);
        scene.overlay().showText(40)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_3"))
            .pointAt(new Vec3(0, 1, 0))
            .placeNearTarget();
        scene.idle(45);
        xAxis.show(A_LONG_TIME);
        scene.overlay().showText(40)
            .text(HexPonderUtils.tr("vector", "text_4"))
            .pointAt(new Vec3(6, 1, 0))
            .placeNearTarget();
        scene.idle(45);
        yAxis.show(A_LONG_TIME);
        scene.overlay().showText(40)
            .text(HexPonderUtils.tr("vector", "text_5"))
            .pointAt(new Vec3(0, 7, 0))
            .placeNearTarget();
        scene.idle(45);
        zAxis.show(A_LONG_TIME);
        scene.overlay().showText(40)
            .text(HexPonderUtils.tr("vector", "text_6"))
            .pointAt(new Vec3(0, 1, 6))
            .placeNearTarget();
        scene.idle(50);

        scene.overlay().showText(50)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_7"));
        scene.idle(55);
        scene.overlay().showText(360).text(HexPonderUtils.tr("vector", "text_8"));
        scene.idle(40);
        scene.overlay().showText(50)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_9"))
            .pointAt(new Vec3(0, 1, 0))
            .placeNearTarget();
        scene.idle(55);
        scene.overlay().showText(50)
            .text(HexPonderUtils.tr("vector", "text_10"))
            .pointAt(new Vec3(2, 1, 0))
            .placeNearTarget();
        scene.idle(55);
        scene.overlay().showText(50)
            .text(HexPonderUtils.tr("vector", "text_11"))
            .pointAt(new Vec3(2, 4, 0))
            .placeNearTarget();
        scene.overlay().showLine(PonderPalette.GREEN, new Vec3(2, 1, 0), new Vec3(2, 4, 0), 110);
        scene.idle(55);
        scene.overlay().showText(50)
            .text(HexPonderUtils.tr("vector", "text_12"))
            .pointAt(new Vec3(2, 4, 1))
            .placeNearTarget();
        scene.overlay().showLine(PonderPalette.BLUE, new Vec3(2, 4, 0), new Vec3(2, 4, 1), 55);
        scene.idle(55);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_13"))
            .pointAt(new Vec3(2, 4, 1));
        scene.idle(65);

        scene.overlay().showText(140)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_14"))
            .pointAt(new Vec3(2, 4, 1));
        scene.idle(45);
        scene.overlay().showText(95)
            .text(HexPonderUtils.tr("vector", "text_15"))
            .pointAt(new Vec3(0, 1, 0))
            .placeNearTarget();
        scene.idle(20);
        scene.world().hideSection(util.select().layer(0), Direction.DOWN);
        scene.idle(25);
        HexPonderUtils.ArrowDisplay vector1 = new HexPonderUtils.ArrowDisplay(scene);
        vector1.size(0.25).start(new Vec3(0.05, 1.05, 0.05)).end(new Vec3(2, 4, 1))
            .color(PonderPalette.SLOW, PonderPalette.SLOW);
        vector1.show(A_LONG_TIME);
        scene.overlay().showText(50)
            .text(HexPonderUtils.tr("vector", "text_16"))
            .pointAt(new Vec3(1, 2.5, 0.5))
            .placeNearTarget();
        scene.idle(55);
        scene.overlay().showText(180)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_17"))
            .pointAt(new Vec3(2, 4, 1));
        scene.idle(30);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(35);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_18"));
        scene.idle(65);
        scene.overlay().showText(50).text(HexPonderUtils.tr("vector", "text_19"));
        scene.idle(55);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_20"));
        scene.idle(65);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_21"))
            .pointAt(new Vec3(2, 4, 1))
            .placeNearTarget();
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_22"))
            .pointAt(new Vec3(2, 4, 1))
            .placeNearTarget();
        scene.idle(65);

        // (0, -0.5, 2) 的箭头末端会低于地面，先隐藏底板再展示。
        scene.world().hideSection(util.select().layer(0), Direction.DOWN);
        scene.idle(15);
        HexPonderUtils.ArrowDisplay vector2 = new HexPonderUtils.ArrowDisplay(scene);
        vector2.size(0.25).start(new Vec3(0, 0.95, 0.05)).end(new Vec3(0, 0.5, 2))
            .color(PonderPalette.FAST, PonderPalette.FAST);
        vector2.show(A_LONG_TIME);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_23"))
            .pointAt(new Vec3(0, 0.5, 2))
            .placeNearTarget();
        scene.idle(65);
        scene.overlay().showText(A_LONG_TIME)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_24"));
        scene.idle(40);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_25"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_26"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(65);
        scene.overlay().showText(45)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_27"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(50);
        HexPonderUtils.ArrowDisplay vector2_1 = new HexPonderUtils.ArrowDisplay(scene);
        vector2_1.size(0.25).start(new Vec3(2, 4, 1.05)).end(new Vec3(2, 3.5, 3))
            .color(PonderPalette.FAST, PonderPalette.FAST);
        HexPonderUtils.ArrowDisplay vector3 = new HexPonderUtils.ArrowDisplay(scene);
        vector3.size(0.25).start(new Vec3(0, 1, 0)).end(new Vec3(2, 3.5, 3))
            .color(PonderPalette.MEDIUM, PonderPalette.MEDIUM);
        vector2_1.show(A_LONG_TIME);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_28"))
            .pointAt(new Vec3(2, 3.75, 2))
            .placeNearTarget();
        scene.idle(30);
        scene.world().hideSection(util.select().layer(0), Direction.DOWN);
        scene.idle(35);
        vector3.show(A_LONG_TIME);
        scene.overlay().showText(100)
            .text(HexPonderUtils.tr("vector", "text_29"))
            .pointAt(new Vec3(2, 3.5, 3))
            .placeNearTarget();
        scene.idle(20);
        scene.rotateCameraY(-50);
        scene.idle(35);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(30);
        scene.rotateCameraY(50);
        scene.idle(30);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("vector", "text_30"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_31"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("vector", "text_32"))
            .pointAt(new Vec3(0, 1, 0));
        scene.idle(35);
        scene.world().hideSection(util.select().layer(0), Direction.DOWN);
        scene.idle(30);
        HexPonderUtils.ArrowDisplay vector4 = new HexPonderUtils.ArrowDisplay(scene);
        vector4.size(0.25).start(new Vec3(0.05, 1, 0)).end(new Vec3(1, 2.5, 0.5))
            .color(PonderPalette.OUTPUT, PonderPalette.OUTPUT);
        vector4.show(A_LONG_TIME);
        scene.overlay().showText(100)
            .text(HexPonderUtils.tr("vector", "text_33"))
            .pointAt(new Vec3(1, 2.5, 0.5))
            .placeNearTarget();
        scene.idle(105);
    }

    public static void stack(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("stack", HexPonderUtils.tr("stack", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(1);
        scene.setSceneOffsetY(-4f);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        HexPonderUtils.StackDisplay stack = new HexPonderUtils.StackDisplay(scene, util, util.grid().at(4, 0, 0));
        Iota iota1 = new ListIota(List.of());
        Iota iota2 = new PatternIota(HexPattern.fromAngles("qaq", HexDir.NORTH_EAST));
        Iota iota3 = new GarbageIota();
        Iota iota4 = new NullIota();
        // Upstream used a translated-text iota which is not part of this repository; a pattern iota
        // is the closest available replacement with a distinct visual.
        Iota iota5 = new PatternIota(HexPattern.fromAngles("w", HexDir.EAST));
        Iota iota6 = new Vec3Iota(new Vec3(2, 3, 1));
        Iota iota7 = new DoubleIota(1437);
        Iota iota8 = new BooleanIota(true);

        scene.overlay().showText(60)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("stack", "text_1"));
        scene.idle(65);
        scene.overlay().showText(60)
            .text(HexPonderUtils.tr("stack", "text_2"));
        scene.idle(5);
        stack.push(iota1, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota2, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota3, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota4, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota5, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota6, A_LONG_TIME);
        scene.idle(5);
        stack.push(iota7, 415);
        scene.idle(30);

        scene.overlay().showText(115)
            .attachKeyFrame()
            .pointAt(stack.tipPos(1))
            .text(HexPonderUtils.tr("stack", "text_3"));
        scene.idle(65);
        scene.overlay().showText(50)
            .pointAt(stack.tipPos(2))
            .text(HexPonderUtils.tr("stack", "text_4"));
        scene.idle(55);

        scene.overlay().showText(A_LONG_TIME)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("stack", "text_5"));
        scene.idle(30);
        stack.push(iota8, 140);
        scene.idle(10);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .pointAt(stack.tipPos(1))
            .text(HexPonderUtils.tr("stack", "text_6"));
        scene.idle(65);
        scene.overlay().showText(40)
            .pointAt(stack.tipPos(2))
            .text(HexPonderUtils.tr("stack", "text_7"))
            .colored(PonderPalette.RED);
        scene.idle(45);
        scene.overlay().showText(60)
            .attachKeyFrame()
            .pointAt(stack.tipPos(1))
            .text(HexPonderUtils.tr("stack", "text_8"));
        scene.idle(20);
        stack.pop();
        scene.idle(45);
        scene.overlay().showText(50)
            .pointAt(stack.tipPos(2))
            .text(HexPonderUtils.tr("stack", "text_9"))
            .colored(PonderPalette.RED);
        scene.idle(55);
        scene.overlay().showText(50)
            .pointAt(stack.tipPos(1))
            .text(HexPonderUtils.tr("stack", "text_10"))
            .colored(PonderPalette.GREEN);
        scene.idle(20);
        stack.pop();
        scene.idle(35);
    }
}
