package pub.pigeon.yggdyy.hexcreating.client;

import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import pub.pigeon.yggdyy.hexcreating.blocks.AnalyticalEngineBlock;
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlocks;
import pub.pigeon.yggdyy.hexcreating.blocks.IotaWireConnectorBlock;
import pub.pigeon.yggdyy.hexcreating.items.HexCreatingItems;

/**
 * Ponder scenes introducing the analytical engine. The scenes build the machine in place so that
 * the tutorial works with the empty base-plate structures shipped by HexCreating.
 */
public final class AnalyticalEngineScenes {
    private AnalyticalEngineScenes() {
    }

    /**
     * Reveals the area the machine is built in. Blocks set with {@code world().setBlock} are only
     * rendered once the section that contains them is shown.
     */
    private static void showArea(SceneBuilder scene, SceneBuildingUtil util,
                                 int x1, int y1, int z1, int x2, int y2, int z2) {
        scene.world().showSection(util.select().fromTo(x1, y1, z1, x2, y2, z2), Direction.DOWN);
    }

    private static BlockPos place(SceneBuilder scene, BlockPos pos, BlockState state) {
        scene.world().setBlock(pos, state, false);
        return pos;
    }

    public static void controller(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("analytical_engine_controller", HexPonderUtils.tr("analytical_engine_controller", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        showArea(scene, util, 1, 1, 1, 3, 1, 3);
        scene.idle(10);

        BlockPos controllerPos = place(scene, new BlockPos(2, 1, 2),
            HexCreatingBlocks.ANALYTICAL_ENGINE_CONTROLLER.defaultBlockState()
                .setValue(AnalyticalEngineBlock.FACING, Direction.NORTH));
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_controller", "text_1"))
            .pointAt(util.vector().blockSurface(controllerPos, Direction.UP))
            .placeNearTarget();
        scene.idle(90);

        BlockPos aluPos = place(scene, new BlockPos(2, 1, 3),
            HexCreatingBlocks.ANALYTICAL_ENGINE_ALU.defaultBlockState());
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_controller", "text_2"))
            .pointAt(util.vector().blockSurface(aluPos, Direction.UP))
            .placeNearTarget();
        scene.idle(90);

        BlockPos interfacePos = place(scene, new BlockPos(2, 1, 1),
            HexCreatingBlocks.ANALYTICAL_ENGINE_KINETIC_INTERFACE.defaultBlockState());
        scene.overlay().showText(100)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_controller", "text_3"))
            .pointAt(util.vector().blockSurface(interfacePos, Direction.UP))
            .placeNearTarget();
        scene.idle(110);
    }

    public static void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("analytical_engine_program", HexPonderUtils.tr("analytical_engine_program", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        showArea(scene, util, 2, 1, 2, 2, 1, 2);
        scene.idle(10);

        BlockPos controllerPos = place(scene, new BlockPos(2, 1, 2),
            HexCreatingBlocks.ANALYTICAL_ENGINE_CONTROLLER.defaultBlockState());
        scene.overlay().showText(90)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_program", "text_1"))
            .pointAt(util.vector().blockSurface(controllerPos, Direction.UP))
            .placeNearTarget();
        scene.idle(40);

        scene.world().createItemEntity(controllerPos.above().getBottomCenter(), Vec3.ZERO,
            new ItemStack(HexCreatingItems.PAPER_REEL));
        scene.idle(60);

        scene.overlay().showText(90)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_program", "text_2"))
            .pointAt(util.vector().blockSurface(controllerPos, Direction.UP))
            .placeNearTarget();
        scene.idle(100);

        scene.overlay().showText(90)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_program", "text_3"))
            .pointAt(util.vector().blockSurface(controllerPos, Direction.UP))
            .placeNearTarget();
        scene.idle(100);
    }

    public static void network(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("analytical_engine_network", HexPonderUtils.tr("analytical_engine_network", "header"));
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        showArea(scene, util, 1, 1, 1, 3, 1, 3);
        scene.idle(10);

        BlockPos controllerPos = place(scene, new BlockPos(2, 1, 2),
            HexCreatingBlocks.ANALYTICAL_ENGINE_CONTROLLER.defaultBlockState());
        scene.overlay().showText(80)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_network", "text_1"))
            .pointAt(util.vector().blockSurface(controllerPos, Direction.UP))
            .placeNearTarget();
        scene.idle(90);

        // 连接器本体是不可见方块，插座由方块状态驱动渲染；这里点亮北/南两个插座以便在场景中可见。
        BlockState connectorState = HexCreatingBlocks.IOTA_WIRE_CONNECTOR.defaultBlockState()
            .setValue(IotaWireConnectorBlock.NORTH, true)
            .setValue(IotaWireConnectorBlock.SOUTH, true);
        BlockPos connectorPos = place(scene, new BlockPos(2, 1, 3), connectorState);
        place(scene, new BlockPos(2, 1, 1), HexCreatingBlocks.IOTA_PACK_OBSERVER.defaultBlockState());
        scene.overlay().showText(110)
            .attachKeyFrame()
            .text(HexPonderUtils.tr("analytical_engine_network", "text_2"))
            .pointAt(util.vector().blockSurface(connectorPos, Direction.UP))
            .placeNearTarget();
        scene.idle(120);
    }
}
