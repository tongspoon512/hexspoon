package pub.pigeon.yggdyy.hexcreating.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

public class IotaPackObserverBlock extends Block implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty CHARGED =
        net.minecraft.world.level.block.state.properties.BooleanProperty.create("charged");

    public IotaPackObserverBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(CHARGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (state.getValue(CHARGED)) {
            return 15;
        }
        // 动态读取相邻缓冲，避免方块状态尚未刷新时红石信号滞后。
        if (level instanceof Level realLevel) {
            boolean charged = realLevel.getBlockEntity(pos.relative(state.getValue(FACING).getOpposite()))
                instanceof SimpleIotaBlock.BufferBlockEntity buffer && buffer.getIota() != null;
            return charged ? 15 : 0;
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SimpleIotaBlock.BufferBlockEntity(pos, state, true);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
        net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        boolean charged = level.getBlockEntity(pos.relative(state.getValue(FACING).getOpposite()))
            instanceof SimpleIotaBlock.BufferBlockEntity buffer && buffer.getIota() != null;
        if (state.getValue(CHARGED) != charged) {
            level.setBlock(pos, state.setValue(CHARGED, charged), 3);
        }
    }
}
