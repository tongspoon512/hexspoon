package dev.hexspoon.sanity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 低理智梦魇实体：继承原版 {@link Interaction} 做受击/碰撞判定，
 * 外观由骑乘其上的原版 {@code BlockDisplay} 呈现。
 * <p>
 * 它不是 {@code LivingEntity}，天然不掉落物品与经验；不落盘，重启后自动消失。
 * 注意 26.1 的 {@code Interaction#hurtServer} 是 final 且恒返回 false，
 * 左键受击通过覆写 {@code skipAttackInteraction} 累计次数实现。
 */
public class SanityNightmareEntity extends Interaction {
    public static final int KIND_HEART = 0;
    public static final int KIND_BREACH = 1;

    private int kind = KIND_HEART;
    private int lifetimeTicks = 15 * 20;
    private int ageTicks = 0;
    private int hitsTaken = 0;
    private int hitsRequired = 1;
    private UUID ownerUuid;
    private boolean visualSpawned = false;
    private Display.BlockDisplay visual;

    public SanityNightmareEntity(EntityType<SanityNightmareEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configure(int kind, UUID ownerUuid, int lifetimeTicks, int hitsRequired) {
        this.kind = kind;
        this.ownerUuid = ownerUuid;
        this.lifetimeTicks = Math.max(1, lifetimeTicks);
        this.hitsRequired = Math.max(1, hitsRequired);
        this.ageTicks = 0;
        this.hitsTaken = 0;
    }

    public int getKind() {
        return kind;
    }

    public boolean isOwnedBy(UUID uuid) {
        return ownerUuid != null && ownerUuid.equals(uuid);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (ownerUuid == null) {
            discard();
            return;
        }
        ageTicks++;
        if (ageTicks >= lifetimeTicks) {
            burstAndDiscard(level);
            return;
        }
        ServerPlayer owner = level.getServer() != null
            ? level.getServer().getPlayerList().getPlayer(ownerUuid) : null;
        if (owner == null || !owner.isAlive() || owner.level() != level) {
            burstAndDiscard(level);
            return;
        }
        if (!visualSpawned) {
            visualSpawned = true;
            spawnVisual(level);
        }
        Vec3 target = owner.position().add(0.0, 0.8, 0.0);
        Vec3 delta = target.subtract(position());
        double dist = delta.length();
        if (dist > 1e-4) {
            double speed = kind == KIND_BREACH ? 0.08 : 0.05;
            Vec3 step = delta.scale(Math.min(speed, dist) / dist);
            setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        }
        if (owner.distanceToSqr(this) <= 1.5 * 1.5) {
            SanityManager.onNightmareTouch(owner);
            burstAndDiscard(level);
        }
    }

    private void spawnVisual(ServerLevel level) {
        Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (display == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("block_state",
            kind == KIND_BREACH ? "minecraft:amethyst_block" : "minecraft:amethyst_cluster");
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        display.setPos(getX(), getY(), getZ());
        level.addFreshEntity(display);
        display.startRiding(this, true, true);
        this.visual = display;
    }

    @Override
    public boolean skipAttackInteraction(Entity entity) {
        if (!level().isClientSide() && entity instanceof ServerPlayer) {
            hitsTaken++;
            if (hitsTaken >= hitsRequired) {
                burstAndDiscard((ServerLevel) level());
            }
        }
        return true;
    }

    private void burstAndDiscard(ServerLevel level) {
        if (!level.isClientSide()) {
            level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.5, getZ(),
                16, 0.4, 0.4, 0.4, 0.02);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.5, getZ(),
                12, 0.3, 0.3, 0.3, 0.02);
        }
        if (visual != null && visual.isAlive()) {
            visual.discard();
        }
        visual = null;
        discard();
    }
}
