package pub.pigeon.yggdyy.hexcreating.boss;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import dev.hexspoon.curse.CurseStrikeManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Boss 的多碰撞箱部件（3 只眼 + 6 条触手，仿末影龙部件实现）。
 * 部件本身不存档、不参与碰撞，所有受到的伤害原样转发给 Boss 本体结算，
 * 这样 Boss 的伤害白名单、受击间隔、阶段锁血与黑闪合并逻辑都只需维护一份。
 */
public class HexCreatingBossPart extends Entity {
    public enum Kind {
        EYE_0, EYE_1, EYE_2,
        TENTACLE_0, TENTACLE_1, TENTACLE_2, TENTACLE_3, TENTACLE_4, TENTACLE_5
    }

    private HexCreatingBoss parent;
    private Kind kind = Kind.EYE_0;
    private float partWidth = 1.6f;
    private float partHeight = 1.6f;

    public HexCreatingBossPart(EntityType<? extends HexCreatingBossPart> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void bind(HexCreatingBoss boss, Kind kind) {
        this.parent = boss;
        this.kind = kind;
    }

    public HexCreatingBoss getParent() {
        return parent;
    }

    public Kind getKind() {
        return kind;
    }

    /** 由 Boss 每 tick 同步中心位置与尺寸（实体坐标在碰撞箱底部，因此向下偏移半高）。 */
    public void sync(Vec3 pos, float width, float height) {
        this.setPos(pos.x, pos.y - height * 0.5, pos.z);
        if (width != partWidth || height != partHeight) {
            partWidth = width;
            partHeight = height;
            refreshDimensions();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (parent == null || !parent.isAlive()) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(partWidth, partHeight);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (parent == null || !parent.isAlive()) {
            discard();
            return false;
        }
        if (CurseStrikeManager.handleDirectMelee(parent, source, amount)) {
            return true;
        }
        return parent.hurtServer(level, source, amount);
    }
}
