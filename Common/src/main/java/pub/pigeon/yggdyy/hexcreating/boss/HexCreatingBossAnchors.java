package pub.pigeon.yggdyy.hexcreating.boss;

import at.petrak.hexcasting.common.lib.HexItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 阶段三「裂隙锚点」：领域内固定三座的原生 BlockDisplay 锚点。
 * 玩家手持紫水晶粉/碎片靠近（4.5 格内）自动引导净化，净化后保护圈可抵挡无量空处锁定并削弱领域。
 */
public final class HexCreatingBossAnchors {
    private static final int ANCHOR_COUNT = 3;
    private static final double GUIDE_RADIUS = 4.5;
    private static final double GUIDE_RADIUS_SQR = GUIDE_RADIUS * GUIDE_RADIUS;
    private static final double PROTECT_RADIUS = 8.0;
    private static final DustParticleOptions CYAN_DUST = new DustParticleOptions(0x7FE8FF, 1.2f);
    private static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(0xB56BFF, 1.2f);

    private static final class Anchor {
        double x;
        double y;
        double z;
        double progress;
        boolean cleansed;
        Display.BlockDisplay display;
    }

    private final List<Anchor> anchors = new ArrayList<>();
    private final Map<UUID, Long> overlayNextTick = new HashMap<>();

    /** 阶段三进入时生成 3 座未净化锚点。 */
    public void spawn(ServerLevel level, HexCreatingBoss boss, double radius) {
        discard();
        double phase = level.getRandom().nextDouble() * Math.PI * 2.0;
        double r = radius * 0.8;
        for (int i = 0; i < ANCHOR_COUNT; i++) {
            double angle = phase + i * (Math.PI * 2.0 / ANCHOR_COUNT);
            double x = boss.getX() + Math.cos(angle) * r;
            double z = boss.getZ() + Math.sin(angle) * r;
            double y = findSurfaceY(level, x, boss.getY(), z);
            Anchor a = new Anchor();
            a.x = x;
            a.y = y;
            a.z = z;
            anchors.add(a);
            spawnDisplay(level, a);
            level.sendParticles(ParticleTypes.PORTAL, a.x, a.y + 0.8, a.z, 40, 0.6, 0.8, 0.6, 0.05);
        }
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
            SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.8f, 0.7f);
    }

    private static double findSurfaceY(ServerLevel level, double x, double baseY, double z) {
        int bx = net.minecraft.util.Mth.floor(x);
        int bz = net.minecraft.util.Mth.floor(z);
        int top = net.minecraft.util.Mth.floor(baseY) + 4;
        int bottom = top - 28;
        for (int y = top; y >= bottom; y--) {
            BlockPos bp = new BlockPos(bx, y, bz);
            BlockState below = level.getBlockState(bp.below());
            BlockState at = level.getBlockState(bp);
            BlockState above = level.getBlockState(bp.above());
            if (!below.isAir() && at.isAir() && above.isAir()) {
                return y;
            }
        }
        return baseY + 2.0;
    }

    private void spawnDisplay(ServerLevel level, Anchor a) {
        if (a.display != null && a.display.isAlive()) {
            a.display.discard();
        }
        Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (display == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("block_state", a.cleansed ? "minecraft:sea_lantern" : "minecraft:amethyst_block");
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        display.setPos(a.x - 0.5, a.y, a.z - 0.5);
        level.addFreshEntity(display);
        a.display = display;
    }

    public void tick(ServerLevel level, HexCreatingBoss boss) {
        if (anchors.isEmpty()) {
            return;
        }
        // 清理过期动作栏提示冷却
        long gameNow = level.getGameTime();
        overlayNextTick.entrySet().removeIf(e -> e.getValue() < gameNow - 400L);

        // 每 20 tick 确保显示实体存在并补充粒子环
        for (Anchor a : anchors) {
            if (a.display == null || !a.display.isAlive()) {
                spawnDisplay(level, a);
            }
            if (level.getGameTime() % 20L == 0L) {
                double r = 0.85;
                for (int s = 0; s < 6; s++) {
                    double ang = s * Math.PI / 3.0 + gameNow * 0.02;
                    level.sendParticles(a.cleansed ? CYAN_DUST : PURPLE_DUST,
                        a.x + Math.cos(ang) * r, a.y + 0.5, a.z + Math.sin(ang) * r,
                        1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }

        if (level.getGameTime() % 10L != 0L) {
            return;
        }

        for (Anchor a : anchors) {
            if (a.cleansed) {
                continue;
            }
            Vec3 center = new Vec3(a.x, a.y + 0.5, a.z);
            ServerPlayer guide = nearestPlayerWithCrystal(level, center);
            if (guide != null) {
                a.progress = Math.min(100.0, a.progress + 10.0);
                if (!guide.isCreative()) {
                    ItemStack mat = findMaterialStack(guide);
                    if (!mat.isEmpty()) {
                        mat.shrink(1);
                    }
                }
                spawnProgressParticles(level, a);
                if (a.progress >= 100.0 - 1e-4) {
                    cleanse(level, a);
                }
            }
            // 附近玩家的进度提示（节流每 15 tick）
            for (ServerPlayer p : level.players()) {
                if (!p.isAlive() || p.isSpectator()) {
                    continue;
                }
                Vec3 pp = p.position();
                double d2 = (pp.x - a.x) * (pp.x - a.x) + (pp.z - a.z) * (pp.z - a.z);
                if (d2 > 7.0 * 7.0) {
                    continue;
                }
                UUID pid = p.getUUID();
                long nextAllowed = overlayNextTick.getOrDefault(pid, 0L);
                if (gameNow < nextAllowed) {
                    continue;
                }
                overlayNextTick.put(pid, gameNow + 15L);
                if (guide != null) {
                    String bar = buildProgressBar(a.progress / 100.0);
                    p.sendOverlayMessage(Component.translatable("hexcreating.boss.anchor.progress", bar));
                } else {
                    p.sendOverlayMessage(Component.translatable("hexcreating.boss.anchor.need_crystal"));
                }
            }
        }
    }

    private static String buildProgressBar(double fraction) {
        int filled = Math.max(0, Math.min(10, (int) Math.round(fraction * 10.0)));
        StringBuilder sb = new StringBuilder("§b");
        for (int i = 0; i < 10; i++) {
            sb.append(i < filled ? "█" : "░");
        }
        sb.append(" §f").append((int) Math.round(fraction * 100.0)).append("%");
        return sb.toString();
    }

    private static ServerPlayer nearestPlayerWithCrystal(ServerLevel level, Vec3 center) {
        ServerPlayer best = null;
        double bestSqr = GUIDE_RADIUS_SQR;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.level() != level) {
                continue;
            }
            double dx = p.getX() - center.x;
            double dy = p.getY() - center.y;
            double dz = p.getZ() - center.z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > bestSqr) {
                continue;
            }
            if (!p.isCreative() && findMaterialStack(p).isEmpty()) {
                continue;
            }
            best = p;
            bestSqr = d2;
        }
        return best;
    }

    private static ItemStack findMaterialStack(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (isCrystalMaterial(main)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (isCrystalMaterial(off)) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    private static boolean isCrystalMaterial(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item == HexItems.AMETHYST_DUST || item == Items.AMETHYST_SHARD;
    }

    private static void spawnProgressParticles(ServerLevel level, Anchor a) {
        int count = 6 + (int) (a.progress / 10.0);
        level.sendParticles(CYAN_DUST, a.x, a.y + 0.6, a.z, count, 0.35, 0.35, 0.35, 0.03);
    }

    private void cleanse(ServerLevel level, Anchor a) {
        a.cleansed = true;
        a.progress = 100.0;
        spawnDisplay(level, a);
        level.sendParticles(ParticleTypes.END_ROD, a.x, a.y + 0.8, a.z, 50, 0.6, 0.8, 0.6, 0.05);
        level.playSound(null, a.x, a.y + 0.5, a.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.6f, 1.2f);
        int done = cleansedCount();
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable("hexcreating.boss.anchor.cleansed", done, ANCHOR_COUNT));
        }
    }

    public int cleansedCount() {
        int n = 0;
        for (Anchor a : anchors) {
            if (a.cleansed) {
                n++;
            }
        }
        return n;
    }

    /** 领域抽理智倍率：每净化 1 座降低 15%。 */
    public double domainDrainMultiplier() {
        return Math.max(0.1, 1.0 - 0.15 * cleansedCount());
    }

    /** 无量空处基础锁定时长倍率：每净化 1 座降低 15%。 */
    public double voidLockMultiplier() {
        return Math.max(0.2, 1.0 - 0.15 * cleansedCount());
    }

    /** 玩家是否处于任一已净化锚点的保护圈内。 */
    public boolean isProtectedByAnchor(Vec3 pos) {
        for (Anchor a : anchors) {
            if (!a.cleansed) {
                continue;
            }
            double dx = pos.x - a.x;
            double dz = pos.z - a.z;
            double dy = pos.y - a.y;
            if (dx * dx + dz * dz <= PROTECT_RADIUS * PROTECT_RADIUS && Math.abs(dy) <= 12.0) {
                return true;
            }
        }
        return false;
    }

    public void save(ValueOutput output) {
        int[] packed = new int[anchors.size() * 5];
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            int base = i * 5;
            packed[base] = (int) Math.round(a.x * 100.0);
            packed[base + 1] = (int) Math.round(a.y * 100.0);
            packed[base + 2] = (int) Math.round(a.z * 100.0);
            packed[base + 3] = (int) Math.round(a.progress);
            packed[base + 4] = a.cleansed ? 1 : 0;
        }
        output.putIntArray("p3_anchors", packed);
    }

    public void load(ValueInput input) {
        anchors.clear();
        int[] packed = input.getIntArray("p3_anchors").orElse(null);
        if (packed == null || packed.length < 5 || packed.length % 5 != 0) {
            return;
        }
        for (int base = 0; base < packed.length; base += 5) {
            Anchor a = new Anchor();
            a.x = packed[base] / 100.0;
            a.y = packed[base + 1] / 100.0;
            a.z = packed[base + 2] / 100.0;
            a.progress = packed[base + 3];
            a.cleansed = packed[base + 4] != 0;
            anchors.add(a);
        }
    }

    public void discard() {
        for (Anchor a : anchors) {
            if (a.display != null && a.display.isAlive()) {
                a.display.discard();
            }
            a.display = null;
        }
        anchors.clear();
        overlayNextTick.clear();
    }
}
