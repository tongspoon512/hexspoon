package pub.pigeon.yggdyy.hexcreating.blocks;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlockEntities;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IIotaTerminalHost;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IotaPack;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IotaTerminal;

import java.util.List;

/**
 * A compact iota buffer used by the reader/writer pair. The Create belt/arm integration is
 * intentionally left for a later milestone; the block itself already stores and exposes an iota.
 */
public class SimpleIotaBlock extends Block implements EntityBlock {
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction> FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public final boolean readOnly;

    public SimpleIotaBlock(Properties properties, boolean readOnly) {
        super(properties);
        this.readOnly = readOnly;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BufferBlockEntity(pos, state, this.readOnly);
    }

    public static class BufferBlockEntity extends HexBlockEntity implements IIotaTerminalHost {
        private static final String TAG_IOTA = "iota";
        private final boolean readOnly;
        private final IotaTerminal terminal;
        @Nullable
        private Iota iota;
        // 加载时 level 可能尚未赋值，先保存原始标签，待 level 可用时再反序列化。
        @Nullable
        private CompoundTag pendingIotaTag;

        public BufferBlockEntity(BlockPos pos, BlockState state, boolean readOnly) {
            super(HexCreatingBlockEntities.SIMPLE_IOTA_BUFFER, pos, state);
            this.readOnly = readOnly;
            this.terminal = new IotaTerminal(this, 0);
        }

        @Override
        public void setLevel(Level level) {
            super.setLevel(level);
            this.resolvePendingIota();
        }

        public void ensureLoaded() {
            this.resolvePendingIota();
        }

        private void resolvePendingIota() {
            if (!(this.level instanceof ServerLevel serverLevel) || this.pendingIotaTag == null) {
                return;
            }
            CompoundTag saved = this.pendingIotaTag;
            this.pendingIotaTag = null;
            this.iota = IotaType.deserialize(saved, serverLevel);
        }

        public @Nullable Iota getIota() {
            this.resolvePendingIota();
            return this.iota;
        }

        public void setIota(@Nullable Iota iota) {
            if (this.readOnly) {
                return;
            }
            this.pendingIotaTag = null;
            this.iota = iota;
            this.sync();
            this.notifyObservers();
        }

        private void notifyObservers() {
            if (this.level != null) {
                this.level.updateNeighborsAt(this.worldPosition, this.getBlockState().getBlock());
            }
        }

        public boolean isReadOnly() {
            return this.readOnly;
        }

        @Override
        protected void saveModData(CompoundTag tag) {
            this.resolvePendingIota();
            this.terminal.writeNbt(tag);
            if (this.iota != null) {
                tag.put(TAG_IOTA, IotaType.serialize(this.iota));
            } else if (this.pendingIotaTag != null) {
                tag.put(TAG_IOTA, this.pendingIotaTag.copy());
            }
        }

        @Override
        protected void loadModData(CompoundTag tag) {
            this.terminal.readNbt(tag);
            this.iota = null;
            this.pendingIotaTag = tag.getCompound(TAG_IOTA).map(CompoundTag::copy).orElse(null);
            this.resolvePendingIota();
        }

        @Override
        public List<IotaTerminal> getTerminals() {
            return List.of(this.terminal);
        }

        @Override
        public boolean tryReceiveIotaPack(IotaPack pack, IotaTerminal from, IotaTerminal to) {
            if (this.readOnly) {
                return false;
            }
            this.pendingIotaTag = null;
            this.iota = pack.iota;
            this.sync();
            this.notifyObservers();
            return true;
        }

        @Override
        public @Nullable IotaTerminal getDefaultTerminal(IotaTerminal from) {
            return this.terminal;
        }
    }
}
