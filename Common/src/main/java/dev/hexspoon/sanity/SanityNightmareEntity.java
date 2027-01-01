package dev.hexspoon.sanity;

import at.petrak.hexcasting.common.lib.HexItems;
import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.config.SanityServerConfig;
import dev.hexspoon.items.HexSpoonCommonItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 低理智梦魇实体：继承原版 {@link Interaction} 做受击/碰撞判定，
 * 外观由骑乘其上的原版 {@code BlockDisplay} 呈现。
 * <p>
 * 三类：游离心象（可被拍散回理智）、失神梦魇与显形梦魇（击杀掉「妄思残质」并回理智）。
 * 不落盘，重启后自动消失；超时或触碰玩家自然消散无战利品。
 */
public class SanityNightmareEntity extends Interaction {
    public static final int KIND_HEART = 0;
    public static final int KIND_BREACH = 1;
    public static final int KIND_MANIFEST = 2;

    private int kind = KIND_HEART;
    private int lifetimeTicks = 25 * 20;
    private int ageTicks = 0;
    private int hitsTaken = 0;
    private int hitsRequired = 2;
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
            double speed = kind == KIND_MANIFEST ? 0.075 : (kind == KIND_BREACH ? 0.08 : 0.05);
            Vec3 step = delta.scale(Math.min(speed, dist) / dist);
            setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        }
        if (kind == KIND_MANIFEST && ageTicks % 4 == 0) {
            level.sendParticles(ParticleTypes.SOUL, getX() + 0.5, getY() + 0.4, getZ() + 0.5,
                1, 0.2, 0.2, 0.2, 0.01);
        }
        if (owner.distanceToSqr(this) <= 1.5 * 1.5) {
            if (kind == KIND_MANIFEST) {
                SanityManager.onManifestNightmareTouch(owner);
            } else {
                SanityManager.onNightmareTouch(owner);
            }
            burstAndDiscard(level);
        }
    }

    private void spawnVisual(ServerLevel level) {
        Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (display == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        String block = kind == KIND_MANIFEST ? "minecraft:sculk"
            : (kind == KIND_BREACH ? "minecraft:amethyst_block" : "minecraft:amethyst_cluster");
        tag.putString("block_state", block);
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        display.setPos(getX(), getY(), getZ());
        level.addFreshEntity(display);
        display.startRiding(this, true, true);
        this.visual = display;
    }

    @Override
    public boolean skipAttackInteraction(Entity entity) {
        if (!level().isClientSide() && entity instanceof ServerPlayer attacker) {
            hitsTaken++;
            ServerLevel level = (ServerLevel) level();
            if (hitsTaken >= hitsRequired) {
                dispelledByPlayer(level, attacker);
            } else {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + 0.4, getY() + 0.4, getZ() + 0.4,
                    6, 0.2, 0.2, 0.2, 0.03);
                level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8f, 1.4f);
            }
        }
        return true;
    }

    /** 被玩家主动拍散：心象返还少量理智；失神梦魇与显形梦魇掉落妄思残质并回理智。 */
    private void dispelledByPlayer(ServerLevel level, ServerPlayer killer) {
        SanityServerConfig cfg = HexSpoonConfig.server().sanity();
        Vec3 pos = this.position();
        BlockPos dropPos = BlockPos.containing(pos.x + 0.5, pos.y, pos.z + 0.5);

        if (kind == KIND_HEART) {
            SanityManager.grantNightmareRestore(killer, cfg.getHeartCalmSanityRestore());
            if (level.getRandom().nextFloat() < 0.2f) {
                Block.popResource(level, dropPos, new ItemStack(HexItems.AMETHYST_DUST, 1));
            }
        } else if (kind == KIND_BREACH) {
            if (cfg.getNightmareDropResidueEnabled()) {
                Block.popResource(level, dropPos, new ItemStack(HexSpoonCommonItems.DELIRIUM_RESIDUE, 1));
            }
            SanityManager.grantNightmareRestore(killer, cfg.getBreachNightmareSanityRestore());
        } else {
            if (cfg.getNightmareDropResidueEnabled()) {
                int count = 1 + level.getRandom().nextInt(2);
                Block.popResource(level, dropPos, new ItemStack(HexSpoonCommonItems.DELIRIUM_RESIDUE, count));
            }
            double bonus = SanityTruthVerse.hasVerse(killer, 6) ? 5.0 : 0.0;
            SanityManager.grantNightmareRestore(killer, cfg.getManifestKillSanityRestore() + bonus);
        }
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f, 0.9f);
        burstAndDiscard(level);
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
