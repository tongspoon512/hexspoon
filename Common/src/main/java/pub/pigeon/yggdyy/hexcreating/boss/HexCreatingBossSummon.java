package pub.pigeon.yggdyy.hexcreating.boss;

import dev.hexspoon.sanity.SanityManager;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 思维之匙 Ponder 最后一幕触发的服务端判定与 Boss 召唤。
 */
public final class HexCreatingBossSummon {
    private static final String[] REQUIRED_ADVANCEMENTS = {
        "enlightenment",
        "opened_eyes",
        "aab_big_cast"
    };

    private HexCreatingBossSummon() {
    }

    public static void handlePonderFinale(ServerPlayer player) {
        if (!HexCreatingBoss.isEnabled()) {
            return;
        }
        if (player.isDeadOrDying() || player.isSpectator()) {
            return;
        }
        if (!player.level().isLoaded(player.blockPosition())) {
            return;
        }
        if (!hasKey(player)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }

        // 三个进度缺一不可
        for (String path : REQUIRED_ADVANCEMENTS) {
            if (!hasAdvancement(server, player, path)) {
                SanityManager.adminAdd(player, -50.0);
                player.sendOverlayMessage(Component.translatable("hexcreating.boss.gate_fail"));
                return;
            }
        }

        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            consumeKey(player);
            HexCreatingBossLoot.dropAll(level, player.position());
            player.sendOverlayMessage(Component.translatable("hexcreating.boss.peaceful"));
            player.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
            if (!player.isDeadOrDying()) {
                player.kill(level);
            }
            return;
        }

        List<? extends HexCreatingBoss> existing = level.getEntities(
            EntityTypeTest.forClass(HexCreatingBoss.class),
            boss -> boss.isAlive() && boss.distanceToSqr(player) <= 64.0 * 64.0);
        if (!existing.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("hexcreating.boss.already_present"));
            return;
        }

        BlockPos spawnPos = findSpawnPos(level, player);
        if (spawnPos == null) {
            player.sendOverlayMessage(Component.translatable("hexcreating.boss.no_room"));
            return;
        }

        HexCreatingBoss boss = HexCreatingBossEntities.OVERTHINKING.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (boss == null) {
            return;
        }
        boss.setPos(spawnPos.getX() + 0.5, spawnPos.getY() + 5.0, spawnPos.getZ() + 0.5);
        boss.setHome(spawnPos);
        boss.setSpawnTicks(60);
        consumeKey(player);
        level.addFreshEntity(boss);
    }

    private static boolean hasAdvancement(MinecraftServer server, ServerPlayer player, String path) {
        AdvancementHolder holder = server.getAdvancements()
            .get(Identifier.fromNamespaceAndPath("hexcasting", path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static boolean hasKey(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (!stack.isEmpty() && stack.getItem() == HexCreatingBossItems.ANOMALOUS_THOUGHT_KEY) {
                return true;
            }
        }
        return false;
    }

    private static boolean consumeKey(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (!stack.isEmpty() && stack.getItem() == HexCreatingBossItems.ANOMALOUS_THOUGHT_KEY) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    private static BlockPos findSpawnPos(ServerLevel level, ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        double horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        double dirX;
        double dirZ;
        if (horizontal < 1e-3) {
            dirX = 0.0;
            dirZ = 1.0;
        } else {
            dirX = look.x / horizontal;
            dirZ = look.z / horizontal;
        }
        double baseX = player.getX() + dirX * 6.0;
        double baseZ = player.getZ() + dirZ * 6.0;
        int baseY = (int) Math.floor(player.getY());
        for (int dy = 0; dy <= 4; dy++) {
            int up = baseY + dy;
            if (isSafeSpawn(level, new BlockPos((int) Math.floor(baseX), up, (int) Math.floor(baseZ)))) {
                return new BlockPos((int) Math.floor(baseX), up, (int) Math.floor(baseZ));
            }
            if (dy > 0) {
                int down = baseY - dy;
                if (isSafeSpawn(level, new BlockPos((int) Math.floor(baseX), down, (int) Math.floor(baseZ)))) {
                    return new BlockPos((int) Math.floor(baseX), down, (int) Math.floor(baseZ));
                }
            }
        }
        return null;
    }

    private static boolean isSafeSpawn(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above())) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        if (below.isAir() || !below.isSolid() || !below.getFluidState().isEmpty()) {
            return false;
        }
        if (below.getBlock() == Blocks.BEDROCK) {
            return false;
        }
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir();
    }
}
