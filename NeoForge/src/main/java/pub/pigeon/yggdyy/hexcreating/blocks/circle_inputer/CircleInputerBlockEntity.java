package pub.pigeon.yggdyy.hexcreating.blocks.circle_inputer;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IIotaTerminalHost;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IotaPack;
import pub.pigeon.yggdyy.hexcreating.api.iotanet.IotaTerminal;
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlockEntities;

import java.util.ArrayList;
import java.util.List;

public class CircleInputerBlockEntity extends HexBlockEntity implements IIotaTerminalHost {
    private static final String TAG_IOTAS = "iotas";

    public List<Iota> iotas = List.of();
    public final IotaTerminal terminal = new IotaTerminal(this, 0);
    // 方块实体加载时 level 可能尚未赋值；先缓存原始 NBT，等 level 可用后再反序列化，避免数据丢失。
    @Nullable
    private CompoundTag pendingIotas;

    public CircleInputerBlockEntity(BlockPos pos, BlockState state) {
        super(HexCreatingBlockEntities.CIRCLE_INPUTER, pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        this.resolvePendingIotas();
    }

    public void ensureLoaded() {
        this.resolvePendingIotas();
    }

    private void resolvePendingIotas() {
        if (!(this.level instanceof ServerLevel serverLevel) || this.pendingIotas == null) {
            return;
        }
        CompoundTag list = this.pendingIotas;
        this.pendingIotas = null;
        List<Iota> loaded = new ArrayList<>();
        int length = list.getIntOr("length", 0);
        for (int i = 0; i < length; i++) {
            var iotaTag = list.getCompound("iota_" + i);
            if (iotaTag.isPresent()) {
                Iota iota = IotaType.deserialize(iotaTag.get(), serverLevel);
                if (iota != null) {
                    loaded.add(iota);
                }
            }
        }
        this.iotas = loaded;
    }

    @Override
    protected void saveModData(CompoundTag tag) {
        this.resolvePendingIotas();
        this.terminal.writeNbt(tag);
        if (this.pendingIotas != null) {
            // level 仍不可用时保留原始标签，避免存档数据丢失。
            tag.put(TAG_IOTAS, this.pendingIotas.copy());
            return;
        }
        CompoundTag list = new CompoundTag();
        list.putInt("length", this.iotas.size());
        for (int i = 0; i < this.iotas.size(); i++) {
            list.put("iota_" + i, IotaType.serialize(this.iotas.get(i)));
        }
        tag.put(TAG_IOTAS, list);
    }

    @Override
    protected void loadModData(CompoundTag tag) {
        this.terminal.readNbt(tag);
        this.pendingIotas = tag.getCompoundOrEmpty(TAG_IOTAS).copy();
        this.iotas = List.of();
        this.resolvePendingIotas();
    }

    @Override
    public List<IotaTerminal> getTerminals() {
        return List.of(this.terminal);
    }

    @Override
    public boolean tryReceiveIotaPack(IotaPack pack, IotaTerminal from, IotaTerminal to) {
        if (!(this.level instanceof ServerLevel)) {
            return false;
        }
        this.resolvePendingIotas();
        CircleInputerBlock.InputType type = this.getBlockState().getValue(CircleInputerBlock.INPUT_TYPE);
        return switch (type) {
            case REJECT -> false;
            case ALWAYS_SINGLE -> {
                this.iotas = List.of(pack.iota);
                this.sync();
                yield true;
            }
            case TRY_MULTIPLE -> {
                if (pack.iota instanceof ListIota listIota) {
                    List<Iota> unpacked = new ArrayList<>();
                    listIota.subIotas().forEach(unpacked::add);
                    this.iotas = unpacked;
                } else {
                    this.iotas = List.of(pack.iota);
                }
                this.sync();
                yield true;
            }
        };
    }

    @Override
    public @Nullable IotaTerminal getDefaultTerminal(IotaTerminal from) {
        return this.terminal;
    }
}
