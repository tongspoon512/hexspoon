package pub.pigeon.yggdyy.hexcreating.boss;

import at.petrak.hexcasting.api.casting.SpellList;
import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.common.msgs.MsgNewSpellPatternS2C;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import at.petrak.hexcasting.common.lib.HexItems;
import dev.hexspoon.curse.CurseStrikeManager;
import dev.hexspoon.sanity.SanityManager;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Boss 弹幕、紫晶地刺与阶段二「思维栈排序」辅助逻辑。
 */
public final class HexCreatingBossCombat {
    private static final int PARTICLE_COLOR = 0xB56BFF;
    private static final double BOLT_DAMAGE = 6.0;
    private static final double SPIKE_DAMAGE = 10.0;
    private static final double REFLECT_DAMAGE = 18.0;
    private static final double REFLECT_SPEED = 1.7;
    private static final int REFLECT_COOLDOWN_TICKS = 10;
    private static final Map<UUID, Long> LAST_REFLECT_TICK = new HashMap<>();

    private HexCreatingBossCombat() {
    }

    public static final class Bolt {
        public Vec3 pos;
        public Vec3 vel;
        public int life;
        public Display.ItemDisplay display;
        public boolean reflected;
        public ServerPlayer reflector;

        public Bolt(Vec3 pos, Vec3 vel, int life) {
            this.pos = pos;
            this.vel = vel;
            this.life = life;
        }
    }

    public static final class Spike {
        public final Vec3 pos;
        public int timer;

        public Spike(Vec3 pos, int timer) {
            this.pos = pos;
            this.timer = timer;
        }
    }

    private static final DustParticleOptions BOLT_OUTER_DUST = new DustParticleOptions(0xC77DFF, 2.2f);
    private static final DustParticleOptions BOLT_CORE_DUST = new DustParticleOptions(0xF6D9FF, 1.4f);
    private static final DustParticleOptions BURST_OUTER_DUST = new DustParticleOptions(0xB56BFF, 2.0f);
    private static final DustParticleOptions BURST_CORE_DUST = new DustParticleOptions(0xF6D9FF, 1.5f);

    public static void spawnBolt(HexCreatingBoss boss, ServerLevel level, ServerPlayer target,
                                 double speedMult, double yawOffsetDegrees) {
        // 从模型巨眼的世界坐标射出，而不是脚底上方两格的暗处。
        Vec3 start = boss.getVisuals().getEyeWorldPos(boss);
        Vec3 dir = target.getEyePosition().subtract(start);
        if (dir.lengthSqr() < 1e-4) {
            return;
        }
        dir = dir.normalize();
        if (yawOffsetDegrees != 0.0) {
            double rad = Math.toRadians(yawOffsetDegrees);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            dir = new Vec3(dir.x * cos - dir.z * sin, dir.y, dir.x * sin + dir.z * cos).normalize();
        }
        Vec3 vel = dir.scale(1.2 * speedMult);
        Bolt bolt = new Bolt(start, vel, 100);
        bolt.display = createBoltDisplay(level, start);
        boss.getBolts().add(bolt);

        // 发射蓄能爆发粒子与音爆，增强发射手感。
        level.sendParticles(BOLT_OUTER_DUST, start.x, start.y, start.z, 40, 0.45, 0.45, 0.45, 0.12);
        level.sendParticles(BOLT_CORE_DUST, start.x, start.y, start.z, 20, 0.25, 0.25, 0.25, 0.08);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, start.x, start.y, start.z, 30, 0.4, 0.4, 0.4, 0.15);
        level.playSound(null, start.x, start.y, start.z,
            SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 1.3f, 1.35f);
    }

    private static Display.ItemDisplay createBoltDisplay(ServerLevel level, Vec3 pos) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (display == null) {
            return null;
        }
        CompoundTag tag = new CompoundTag();
        Tag itemTag = ItemStack.CODEC.encodeStart(NbtOps.INSTANCE,
            new ItemStack(HexItems.CHARGED_AMETHYST)).result().orElse(null);
        if (itemTag != null) {
            tag.put("item", itemTag);
        }
        tag.putString("item_display", "fixed");
        tag.putString("billboard", "center");
        tag.putFloat("view_range", 96.0f);
        tag.putInt("teleport_duration", 2);
        Tag brightnessTag = Brightness.CODEC.encodeStart(NbtOps.INSTANCE, new Brightness(15, 15)).result().orElse(null);
        if (brightnessTag != null) {
            tag.put("brightness", brightnessTag);
        }
        Tag transformTag = Transformation.CODEC.encodeStart(NbtOps.INSTANCE, new Transformation(
            new Vector3f(0.0f, 0.0f, 0.0f), new Quaternionf(), new Vector3f(1.35f, 1.35f, 1.35f),
            new Quaternionf())).result().orElse(null);
        if (transformTag != null) {
            tag.put("transformation", transformTag);
        }
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        display.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(display);
        return display;
    }

    private static void discardBoltDisplay(Bolt bolt) {
        if (bolt.display != null && bolt.display.isAlive()) {
            bolt.display.discard();
        }
        bolt.display = null;
    }

    public static void clearBoltDisplays(ServerLevel level, List<Bolt> bolts) {
        for (Bolt bolt : bolts) {
            discardBoltDisplay(bolt);
        }
    }

    private static void emitBoltImpact(ServerLevel level, Vec3 pos, HexCreatingBoss boss) {
        level.sendParticles(BURST_OUTER_DUST, pos.x, pos.y, pos.z, 70, 0.6, 0.6, 0.6, 0.16);
        level.sendParticles(BURST_CORE_DUST, pos.x, pos.y, pos.z, 36, 0.35, 0.35, 0.35, 0.12);
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.x, pos.y, pos.z, 24, 0.4, 0.4, 0.4, 0.05);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 20, 0.5, 0.5, 0.5, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, pos.x, pos.y, pos.z,
            SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.6f, 0.65f);
    }

    public static void tickBolts(HexCreatingBoss boss, ServerLevel level, List<Bolt> bolts) {
        if (bolts.isEmpty()) {
            return;
        }
        double damage = BOLT_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty());
        Iterator<Bolt> it = bolts.iterator();
        while (it.hasNext()) {
            Bolt bolt = it.next();
            if (--bolt.life <= 0) {
                emitBoltImpact(level, bolt.pos, boss);
                discardBoltDisplay(bolt);
                it.remove();
                continue;
            }
            long gameNow = level.getGameTime();
            if (!bolt.reflected) {
                tryReflectBolt(bolt, boss, level, gameNow);
            }
            Vec3 oldPos = bolt.pos;
            if (bolt.reflected) {
                Vec3 bossCenter = boss.position().add(0.0, 3.5, 0.0);
                Vec3 toBoss = bossCenter.subtract(bolt.pos);
                if (toBoss.lengthSqr() > 1e-4) {
                    Vec3 dir = bolt.vel.normalize().scale(0.8).add(toBoss.normalize().scale(0.2)).normalize();
                    bolt.vel = dir.scale(REFLECT_SPEED);
                }
            }
            Vec3 next = bolt.pos.add(bolt.vel);
            BlockState state = level.getBlockState(BlockPos.containing(next));
            if (!bolt.reflected && !state.isAir() && state.isSolid()) {
                emitBoltImpact(level, bolt.pos, boss);
                discardBoltDisplay(bolt);
                it.remove();
                continue;
            }
            bolt.pos = next;

            // 分段补发尾迹粒子，让高速弹幕拖尾连贯而不是断续光点。
            for (int sub = 0; sub < 4; sub++) {
                Vec3 p = oldPos.lerp(next, (sub + 1) / 4.0);
                level.sendParticles(BOLT_OUTER_DUST, p.x, p.y, p.z, 2, 0.06, 0.06, 0.06, 0.0);
                level.sendParticles(BOLT_CORE_DUST, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
            }
            if ((bolt.life % 2) == 0) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, next.x, next.y, next.z,
                    3, 0.08, 0.08, 0.08, 0.02);
            }
            if ((bolt.life % 3) == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, next.x, next.y, next.z,
                    2, 0.15, 0.15, 0.15, 0.05);
            }
            if (bolt.display != null && bolt.display.isAlive()) {
                bolt.display.setPos(next.x, next.y, next.z);
            }

            if (bolt.pos.distanceToSqr(boss.position()) > 80.0 * 80.0) {
                discardBoltDisplay(bolt);
                it.remove();
                continue;
            }
            if (bolt.reflected) {
                Vec3 bossCenter = boss.position().add(0.0, 3.5, 0.0);
                if (bolt.pos.distanceTo(bossCenter) < 4.5 || boss.getBoundingBox().inflate(1.0).contains(bolt.pos)) {
                    Holder<DamageType> holder = level.registryAccess()
                        .lookupOrThrow(Registries.DAMAGE_TYPE)
                        .getOrThrow(CurseStrikeManager.CURSE_STRIKE_TYPE);
                    DamageSource src = new DamageSource(holder, bolt.reflector, boss);
                    float rd = (float) (REFLECT_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty()));
                    boss.hurtServer(level, src, rd);
                    level.sendParticles(ParticleTypes.EXPLOSION, bolt.pos.x, bolt.pos.y, bolt.pos.z,
                        3, 0.5, 0.5, 0.5, 0.05);
                    level.playSound(null, bolt.pos.x, bolt.pos.y, bolt.pos.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.8f, 0.6f);
                    discardBoltDisplay(bolt);
                    it.remove();
                }
                continue;
            }

            boolean hitPlayer = false;
            for (ServerPlayer player : level.players()) {
                if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                    continue;
                }
                if (player.distanceToSqr(bolt.pos) < 1.05 * 1.05) {
                    boolean hurt = player.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
                    if (hurt) {
                        SanityManager.applyMentalImpact(player,
                            HexCreatingBossDifficulty.boltSanityDamage(level.getDifficulty()));
                    }
                    hitPlayer = true;
                    break;
                }
            }
            if (hitPlayer) {
                emitBoltImpact(level, bolt.pos, boss);
                discardBoltDisplay(bolt);
                it.remove();
            }
        }
    }

    /** 玩家朝飞近身前的魔弹挥臂可将其反弹回 Boss。 */
    private static void tryReflectBolt(Bolt bolt, HexCreatingBoss boss, ServerLevel level, long gameNow) {
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.level() != level || !player.swinging) {
                continue;
            }
            long last = LAST_REFLECT_TICK.getOrDefault(player.getUUID(), -1000L);
            if (gameNow - last < REFLECT_COOLDOWN_TICKS) {
                continue;
            }
            Vec3 playerCenter = player.position().add(0.0, 1.1, 0.0);
            Vec3 toBolt = bolt.pos.subtract(playerCenter);
            if (toBolt.length() > 2.4) {
                continue;
            }
            if (player.getViewVector(1.0f).dot(toBolt.normalize()) <= 0.2) {
                continue;
            }
            bolt.reflected = true;
            bolt.reflector = player;
            bolt.life = 60;
            LAST_REFLECT_TICK.put(player.getUUID(), gameNow);
            Vec3 bossCenter = boss.position().add(0.0, 3.5, 0.0);
            bolt.vel = bossCenter.subtract(bolt.pos).normalize().scale(REFLECT_SPEED);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, bolt.pos.x, bolt.pos.y, bolt.pos.z,
                20, 0.3, 0.3, 0.3, 0.1);
            level.playSound(null, bolt.pos.x, bolt.pos.y, bolt.pos.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2f, 1.2f);
            break;
        }
    }

    public static void tickSpikes(HexCreatingBoss boss, ServerLevel level, List<Spike> spikes) {
        if (spikes.isEmpty()) {
            return;
        }
        Iterator<Spike> it = spikes.iterator();
        while (it.hasNext()) {
            Spike spike = it.next();
            if (spike.timer <= 0) {
                it.remove();
                continue;
            }
            if ((spike.timer & 1) == 0) {
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * 2.0 * i / 8.0;
                    double x = spike.pos.x + Math.cos(angle) * 2.2;
                    double z = spike.pos.z + Math.sin(angle) * 2.2;
                    level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.0f),
                        x, spike.pos.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
                    level.sendParticles(ParticleTypes.END_ROD,
                        x, spike.pos.y + 0.1, z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            spike.timer--;
            if (spike.timer == 0) {
                double damage = SPIKE_DAMAGE * HexCreatingBossDifficulty.attackMultiplier(level.getDifficulty());
                for (ServerPlayer player : level.players()) {
                    if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                        continue;
                    }
                    if (player.distanceToSqr(spike.pos) <= 2.2 * 2.2) {
                        player.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
                    }
                }
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    spike.pos.x, spike.pos.y + 0.5, spike.pos.z, 24, 0.5, 0.8, 0.5, 0.05);
                level.playSound(null, spike.pos.x, spike.pos.y, spike.pos.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.5f, 0.7f);
                it.remove();
            }
        }
    }

    /**
     * 向玩家法杖思维栈栈顶压入一个包含 10 个整数的列表。
     * 若压入后超过可序列化上限则放弃本次压入并返回 false。
     */
    public static boolean pushSortList(ServerPlayer player, int[] values) {
        CastingVM vm = IXplatAbstractions.INSTANCE.getStaffcastVM(player, InteractionHand.MAIN_HAND);
        CastingImage image = vm.getImage();
        List<Iota> stack = new ArrayList<>(image.getStack());
        List<Iota> inner = new ArrayList<>(values.length);
        for (int value : values) {
            inner.add(new DoubleIota(value));
        }
        stack.add(new ListIota(inner));
        if (IotaType.isTooLargeToSerialize(stack)) {
            return false;
        }
        CastingImage next = image.copy(stack, image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getOpsConsumed(), image.getUserData());
        IXplatAbstractions.INSTANCE.setStaffcastImage(player, next);
        try {
            CastingVM updated = IXplatAbstractions.INSTANCE.getStaffcastVM(player, InteractionHand.MAIN_HAND);
            var descs = updated.generateDescs();
            ExecutionClientView view = new ExecutionClientView(false, ResolvedPatternType.EVALUATED,
                descs.getFirst(), descs.getSecond());
            IXplatAbstractions.INSTANCE.sendPacketToPlayer(player, new MsgNewSpellPatternS2C(view, -1));
        } catch (Throwable ignored) {
            // 栈预览同步失败不影响实际压栈
        }
        return true;
    }

    /**
     * 判断玩家思维栈栈顶列表是否已按要求非降序排好，且数值与本轮下发的列表完全一致。
     */
    public static boolean isTopListSorted(ServerPlayer player, int[] expected) {
        CastingVM vm = IXplatAbstractions.INSTANCE.getStaffcastVM(player, InteractionHand.MAIN_HAND);
        List<Iota> stack = vm.getImage().getStack();
        if (stack.isEmpty()) {
            return false;
        }
        Iota top = stack.get(stack.size() - 1);
        if (!(top instanceof ListIota listIota)) {
            return false;
        }
        SpellList list = listIota.getList();
        if (list.size() != expected.length) {
            return false;
        }
        int[] actual = new int[expected.length];
        int index = 0;
        for (Iota iota : list) {
            if (index >= actual.length || !(iota instanceof DoubleIota doubleIota)) {
                return false;
            }
            double value = doubleIota.getDouble();
            if (!Double.isFinite(value) || value != Math.rint(value) || value < 0.0 || value > 255.0) {
                return false;
            }
            actual[index++] = (int) value;
        }
        if (index != actual.length) {
            return false;
        }
        for (int i = 1; i < actual.length; i++) {
            if (actual[i - 1] > actual[i]) {
                return false;
            }
        }
        int[] sortedActual = actual.clone();
        int[] sortedExpected = expected.clone();
        Arrays.sort(sortedActual);
        Arrays.sort(sortedExpected);
        return Arrays.equals(sortedActual, sortedExpected);
    }
}
