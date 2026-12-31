package pub.pigeon.yggdyy.hexcreating.boss;

import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Boss 外观与多碰撞箱部件的运行时管理。
 * <p>
 * 外观由 10 个独立的 {@link Display.BlockDisplay} 组成：躯干、3 只眼、6 条触手，
 * 通过位置补偿实现绕模型枢轴的旋转（不使用 Mixin / 反射 / 私有 API）。
 * 同时管理 3 个眼睛部件与 6 个触手部件（{@link HexCreatingBossPart}），
 * 让躯干、眼、触手都能被玩家命中并统一把伤害转发给 Boss 本体。
 */
public final class HexCreatingBossVisuals {
    /** 模型单位 → 格的换算系数（全局缩放 7.0 = 原 2.8 的 2.5 倍）。 */
    private static final float UNIT = 7.0f / 16.0f;
    private static final float MODEL_SCALE = 7.0f;
    /** 模型整体平移：让躯干包围盒中心对齐实体碰撞箱中心（实体碰撞箱 9×9，中心在 y=4.5）。 */
    private static final Vec3 MODEL_OFFSET = new Vec3(-6.875, -3.31, -6.175);

    private static final Vec3[] EYE_PIVOTS = {
        new Vec3(16.0, 18.7, 16.175),
        new Vec3(10.96, 21.85, 16.525),
        new Vec3(21.32, 15.27, 17.05)
    };
    private static final Vec3[] TENTACLE_ROOTS = {
        new Vec3(19.026, 12.75, 17.101),
        new Vec3(16.559, 12.4, 17.971),
        new Vec3(13.533, 12.75, 18.07),
        new Vec3(12.974, 12.26, 14.899),
        new Vec3(15.441, 12.75, 12.829),
        new Vec3(18.467, 12.54, 13.93)
    };
    private static final Vec3[] TENTACLE_MIDS = {
        new Vec3(24.617, 5.569, 19.136),
        new Vec3(17.737, 4.219, 24.652),
        new Vec3(9.705, 7.045, 21.283),
        new Vec3(6.936, 3.722, 12.701),
        new Vec3(14.408, 5.569, 6.969),
        new Vec3(22.295, 7.073, 10.717)
    };
    private static final Vec3[] TENTACLE_TIPS = {
        new Vec3(30.209, -1.428, 21.171),
        new Vec3(18.914, -2.833, 31.331),
        new Vec3(5.876, 0.43, 24.495),
        new Vec3(0.898, -3.687, 10.503),
        new Vec3(13.375, -1.428, 1.11),
        new Vec3(26.124, 0.696, 7.505)
    };

    private static final int EYE_COUNT = 3;
    private static final int TENTACLE_COUNT = 6;

    private final List<PartDisplay> displays = new ArrayList<>();
    private final List<HexCreatingBossPart> parts = new ArrayList<>();
    private final Vec3[] eyeWorld = new Vec3[EYE_COUNT];
    private final Vec3[] tentacleMidWorld = new Vec3[TENTACLE_COUNT];
    private boolean spawned = false;

    private final long[] nextBlinkAt = new long[EYE_COUNT];
    private final long[] blinkStart = new long[EYE_COUNT];
    private final Vec3[] lashTargets = new Vec3[TENTACLE_COUNT];
    private final long[] lashUntil = new long[TENTACLE_COUNT];

    private enum DisplayKind {
        BODY, EYE, TENTACLE
    }

    private static final class PartDisplay {
        final Display.BlockDisplay display;
        final DisplayKind kind;
        final int index;
        final Vec3 pivot;

        PartDisplay(Display.BlockDisplay display, DisplayKind kind, int index, Vec3 pivot) {
            this.display = display;
            this.kind = kind;
            this.index = index;
            this.pivot = pivot;
        }
    }

    /** 生成 10 个外观显示与 9 个碰撞部件；同时清理旧版骑乘在 Boss 上的 BlockDisplay。 */
    public void ensure(HexCreatingBoss boss, ServerLevel level) {
        if (spawned) {
            return;
        }
        spawned = true;
        long now = level.getGameTime();
        for (int i = 0; i < EYE_COUNT; i++) {
            nextBlinkAt[i] = now + 40 + level.getRandom().nextInt(80);
            blinkStart[i] = -1000L;
            eyeWorld[i] = boss.position();
        }
        for (int i = 0; i < TENTACLE_COUNT; i++) {
            lashTargets[i] = null;
            lashUntil[i] = -1L;
            tentacleMidWorld[i] = boss.position();
        }

        // 清理旧版本残留的骑乘 BlockDisplay 乘客（旧写法把 block_state 存成纯字符串，解析失败后实际是 AIR 隐形）。
        for (Entity passenger : List.copyOf(boss.getPassengers())) {
            if (passenger instanceof Display.BlockDisplay) {
                passenger.stopRiding();
                passenger.discard();
            }
        }

        spawnDisplay(level, boss, "body", DisplayKind.BODY, 0, Vec3.ZERO);
        for (int i = 0; i < EYE_COUNT; i++) {
            spawnDisplay(level, boss, "eye_" + i, DisplayKind.EYE, i, EYE_PIVOTS[i]);
        }
        for (int i = 0; i < TENTACLE_COUNT; i++) {
            spawnDisplay(level, boss, "tentacle_" + i, DisplayKind.TENTACLE, i, TENTACLE_ROOTS[i]);
        }

        // 多碰撞箱部件：3 眼 + 6 触手
        for (int i = 0; i < EYE_COUNT; i++) {
            spawnPart(level, boss, HexCreatingBossPart.Kind.values()[i]);
        }
        for (int i = 0; i < TENTACLE_COUNT; i++) {
            spawnPart(level, boss, HexCreatingBossPart.Kind.values()[EYE_COUNT + i]);
        }
        tick(boss, level, now);
    }

    private void spawnDisplay(ServerLevel level, HexCreatingBoss boss, String partName,
                              DisplayKind kind, int index, Vec3 pivot) {
        Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (display == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        BlockState state = coreState(partName);
        Tag stateTag = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).result().orElse(null);
        if (stateTag != null) {
            tag.put("block_state", stateTag);
        }
        tag.putString("billboard", "fixed");
        tag.putFloat("view_range", 96.0f);
        // 与普通实体的客户端插值步数一致，避免模型与碰撞箱在移动/转向时出现插值差
        tag.putInt("teleport_duration", 3);
        tag.putFloat("width", 24.0f);
        tag.putFloat("height", 24.0f);
        Tag brightnessTag = encode(Brightness.CODEC, new Brightness(15, 15));
        if (brightnessTag != null) {
            tag.put("brightness", brightnessTag);
        }
        Transformation transformation = new Transformation(new Vector3f(
            (float) MODEL_OFFSET.x, (float) MODEL_OFFSET.y, (float) MODEL_OFFSET.z),
            new Quaternionf(),
            new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE),
            new Quaternionf());
        Tag transformTag = encode(Transformation.CODEC, transformation);
        if (transformTag != null) {
            tag.put("transformation", transformTag);
        }
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        display.setPos(boss.getX(), boss.getY(), boss.getZ());
        level.addFreshEntity(display);
        displays.add(new PartDisplay(display, kind, index, pivot));
    }

    private static BlockState coreState(String partName) {
        Block block = BuiltInRegistries.BLOCK.getValue(
            Identifier.fromNamespaceAndPath("hexcreating", "overthinking_core"));
        BlockState state = block.defaultBlockState();
        return withPart(state, partName);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState withPart(BlockState state, String partName) {
        for (Property property : state.getProperties()) {
            if (property.getName().equals("part")) {
                Optional<?> value = property.getValue(partName);
                if (value.isPresent()) {
                    return state.setValue(property, (Comparable) value.get());
                }
            }
        }
        return state;
    }

    private void spawnPart(ServerLevel level, HexCreatingBoss boss, HexCreatingBossPart.Kind kind) {
        HexCreatingBossPart part = HexCreatingBossEntities.OVERTHINKING_PART.create(level, EntitySpawnReason.COMMAND);
        if (part == null) {
            return;
        }
        part.bind(boss, kind);
        part.setPos(boss.getX(), boss.getY(), boss.getZ());
        level.addFreshEntity(part);
        parts.add(part);
    }

    /** 每 tick 计算动画与枢轴变换，并同步 10 个显示与 9 个部件。 */
    public void tick(HexCreatingBoss boss, ServerLevel level, long now) {
        if (!spawned) {
            return;
        }
        Vec3 bossPos = boss.position();
        float bossYaw = boss.getYRot();
        Quaternionf rBoss = rotationYawPitch(bossYaw, 0.0f);
        ServerPlayer lookTarget = nearestPlayer(boss, level, 64.0);

        for (PartDisplay entry : displays) {
            if (entry.display == null || !entry.display.isAlive()) {
                continue;
            }
            float localYaw = 0.0f;
            float localPitch = 0.0f;
            Vec3 offset = Vec3.ZERO;

            switch (entry.kind) {
                case BODY -> {
                }
                case EYE -> {
                    if (lookTarget != null) {
                        Vec3 dir = lookTarget.getEyePosition().subtract(bossPos);
                        if (dir.lengthSqr() > 1e-4) {
                            double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
                            float worldYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
                            float worldPitch = (float) (-Math.toDegrees(Math.atan2(dir.y, Math.max(1e-4, horiz))));
                            localYaw = Mth.clamp(Mth.wrapDegrees(worldYaw - bossYaw), -12.0f, 12.0f);
                            localPitch = Mth.clamp(worldPitch, -10.0f, 10.0f);
                        }
                    }
                    // 眨眼：眼睛沿模型 -Z 方向缩回眼眶内再弹回
                    if (now >= nextBlinkAt[entry.index]) {
                        blinkStart[entry.index] = now;
                        int gap = boss.getPhase() >= 2 ? 60 : 90;
                        nextBlinkAt[entry.index] = now + gap + level.getRandom().nextInt(50);
                    }
                    long elapsed = now - blinkStart[entry.index];
                    if (elapsed >= 0 && elapsed <= 5) {
                        double phase = Math.sin(elapsed / 5.0 * Math.PI);
                        offset = new Vec3(0.0, 0.0, -3.2 * phase);
                    }
                }
                case TENTACLE -> {
                    int i = entry.index;
                    localYaw = (float) (8.0 * Math.sin(now * 0.08 + i * 1.1) + 4.0 * Math.sin(now * 0.03 + i * 0.7));
                    localPitch = (float) (10.0 * Math.sin(now * 0.07 + i * 0.9));
                    if (lashTargets[i] != null && now <= lashUntil[i]) {
                        Vec3 rootWorld = pivotWorld(bossPos, rBoss, TENTACLE_ROOTS[i]);
                        Vec3 aim = lashTargets[i].subtract(rootWorld);
                        if (aim.lengthSqr() > 1e-4) {
                            aim = aim.normalize();
                            // 世界方向转回 Boss 局部方向
                            Quaternionf invBoss = new Quaternionf(rBoss).conjugate();
                            Vec3 localAim = rotate(invBoss, aim);
                            Vec3 chainDir = TENTACLE_TIPS[i].subtract(TENTACLE_ROOTS[i]);
                            localYaw = Mth.clamp(azimuth(localAim) - azimuth(chainDir), -70.0f, 70.0f);
                            localPitch = Mth.clamp(elevation(localAim) - elevation(chainDir), -70.0f, 70.0f);
                        }
                    } else if (lashTargets[i] != null) {
                        lashTargets[i] = null;
                    }
                }
                default -> {
                }
            }

            Quaternionf rEnt = rotationYawPitch(bossYaw + localYaw, localPitch);
            float dispYaw = bossYaw + localYaw;
            float dispPitch = localPitch;

            // 渲染器中模型点 u 的世界坐标为 P(u) = dispPos + R_ent * (MODEL_OFFSET + UNIT*u)，
            // 而 transformation 已包含 MODEL_OFFSET 平移，这里必须减去 R_ent 作用下的枢轴偏移，
            // 才能让枢轴点 P(pivot) 精确落在 bossPos + R_boss * (MODEL_OFFSET + UNIT*pivot)。
            Vec3 pivotOffset = MODEL_OFFSET.add(entry.pivot.scale(UNIT));
            Vec3 dispPos = bossPos
                .add(rotate(rBoss, pivotOffset))
                .subtract(rotate(rEnt, pivotOffset))
                .add(rotate(rEnt, offset.scale(UNIT)));

            entry.display.setPos(dispPos.x, dispPos.y, dispPos.z);
            entry.display.setYRot(dispYaw);
            entry.display.yRotO = dispYaw;
            entry.display.setXRot(dispPitch);
            entry.display.xRotO = dispPitch;

            if (entry.kind == DisplayKind.EYE) {
                eyeWorld[entry.index] = renderedPoint(dispPos, rEnt, EYE_PIVOTS[entry.index]);
            } else if (entry.kind == DisplayKind.TENTACLE) {
                tentacleMidWorld[entry.index] = renderedPoint(dispPos, rEnt, TENTACLE_MIDS[entry.index]);
            }
        }

        syncParts();
    }

    private void syncParts() {
        for (HexCreatingBossPart part : parts) {
            if (part == null || !part.isAlive()) {
                continue;
            }
            HexCreatingBossPart.Kind kind = part.getKind();
            if (kind.ordinal() < EYE_COUNT) {
                part.sync(eyeWorld[kind.ordinal()], 1.6f, 1.6f);
            } else {
                part.sync(tentacleMidWorld[kind.ordinal() - EYE_COUNT], 2.4f, 2.4f);
            }
        }
    }

    private PartDisplay findDisplay(DisplayKind kind, int index) {
        for (PartDisplay entry : displays) {
            if (entry.kind == kind && entry.index == index) {
                return entry;
            }
        }
        return null;
    }

    /** 眼睛（大眼）中心世界坐标，供弹幕与射线作为发射点。 */
    public Vec3 getEyeWorldPos(HexCreatingBoss boss) {
        if (eyeWorld[0] != null) {
            return eyeWorld[0];
        }
        return pivotWorld(boss.position(), rotationYawPitch(boss.getYRot(), 0.0f), EYE_PIVOTS[0]);
    }

    /** 触手尖世界坐标（当前朝向），供触手包抄粒子束使用。 */
    public Vec3 getTentacleTipWorldPos(HexCreatingBoss boss, int tentacleIndex) {
        PartDisplay entry = findDisplay(DisplayKind.TENTACLE, tentacleIndex);
        if (entry != null && entry.display != null) {
            Display.BlockDisplay d = entry.display;
            Vec3 dispPos = new Vec3(d.getX(), d.getY(), d.getZ());
            return renderedPoint(dispPos, rotationYawPitch(d.getYRot(), d.getXRot()), TENTACLE_TIPS[tentacleIndex]);
        }
        return pivotWorld(boss.position(), rotationYawPitch(boss.getYRot(), 0.0f), TENTACLE_TIPS[tentacleIndex]);
    }

    /** 指定触手朝目标位置甩出（触手包抄攻击用）。 */
    public void setLash(HexCreatingBoss boss, int tentacleIndex, Vec3 target, long now, int holdTicks) {
        if (tentacleIndex < 0 || tentacleIndex >= TENTACLE_COUNT) {
            return;
        }
        lashTargets[tentacleIndex] = target;
        lashUntil[tentacleIndex] = now + holdTicks;
    }

    public void clearLash() {
        for (int i = 0; i < TENTACLE_COUNT; i++) {
            lashTargets[i] = null;
            lashUntil[i] = -1L;
        }
    }

    public void discard() {
        for (PartDisplay entry : displays) {
            if (entry.display != null && entry.display.isAlive()) {
                entry.display.discard();
            }
        }
        displays.clear();
        for (HexCreatingBossPart part : parts) {
            if (part != null && part.isAlive()) {
                part.discard();
            }
        }
        parts.clear();
        clearLash();
        spawned = false;
    }

    // ===== 数学辅助 =====

    /** 与实体渲染一致的旋转：先 pitch（绕 X）再 yaw（绕 Y，角度取负）。 */
    private static Quaternionf rotationYawPitch(float yawDeg, float pitchDeg) {
        return new Quaternionf()
            .rotationY((float) Math.toRadians(-yawDeg))
            .mul(new Quaternionf().rotationX((float) Math.toRadians(pitchDeg)));
    }

    private static Vec3 rotate(Quaternionf q, Vec3 v) {
        Vector3f vec = new Vector3f((float) v.x, (float) v.y, (float) v.z);
        vec.rotate(q);
        return new Vec3(vec.x, vec.y, vec.z);
    }

    /** 模型局部点（模型单位）在躯干朝向下的世界坐标。 */
    private static Vec3 pivotWorld(Vec3 bossPos, Quaternionf rBoss, Vec3 point) {
        return bossPos.add(rotate(rBoss, MODEL_OFFSET.add(point.scale(UNIT))));
    }

    /** 与 DisplayRenderer 完全一致的模型点世界坐标换算（u 为模型单位坐标）。 */
    private static Vec3 renderedPoint(Vec3 dispPos, Quaternionf rEnt, Vec3 modelPoint) {
        return dispPos.add(rotate(rEnt, MODEL_OFFSET.add(modelPoint.scale(UNIT))));
    }

    private static float azimuth(Vec3 dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    private static float elevation(Vec3 dir) {
        double horiz = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        return (float) (-Math.toDegrees(Math.atan2(dir.y, Math.max(1e-4, horiz))));
    }

    private static ServerPlayer nearestPlayer(HexCreatingBoss boss, ServerLevel level, double radius) {
        ServerPlayer best = null;
        double bestDist = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.level() != level) {
                continue;
            }
            double dist = player.distanceToSqr(boss);
            if (dist <= bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    private static <T> Tag encode(Codec<T> codec, T value) {
        return codec.encodeStart(NbtOps.INSTANCE, value).result().orElse(null);
    }
}
