package pub.pigeon.yggdyy.hexcreating.boss;

import at.petrak.hexcasting.common.items.storage.ItemScroll;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.HexItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Boss 击杀与和平强制死亡共用的全套战利品掉落。
 */
public final class HexCreatingBossLoot {
    private static final String[] ANCIENT_SCROLL_OPS = {
        "hexcasting:lightning",
        "hexcasting:flight",
        "hexcasting:create_lava",
        "hexcasting:teleport/great",
        "hexcasting:sentinel/create/great",
        "hexcasting:dispel_rain",
        "hexcasting:summon_rain",
        "hexcasting:brainsweep",
        "hexcasting:craft/battery",
        "hexcasting:potion/regeneration",
        "hexcasting:potion/night_vision",
        "hexcasting:potion/absorption",
        "hexcasting:potion/haste",
        "hexcasting:potion/strength",
        "hexspoon:three_suns_adrift",
        "hexspoon:infinite_void",
        "hexspoon:life/idle_transfiguration"
    };

    private HexCreatingBossLoot() {
    }

    public static void dropAll(ServerLevel level, Vec3 center) {
        BlockPos pos = BlockPos.containing(center);

        // 固定 1 张真理之册页
        drop(level, pos, ItemTruthPage.createPageStack(level, -1));

        // 晶态媒质
        drop(level, pos, new ItemStack(HexItems.AMETHYST_DUST, 8 + level.getRandom().nextInt(17)));
        drop(level, pos, new ItemStack(Items.AMETHYST_SHARD, 6 + level.getRandom().nextInt(11)));
        drop(level, pos, new ItemStack(Items.AMETHYST_CLUSTER, 2 + level.getRandom().nextInt(4)));
        drop(level, pos, new ItemStack(HexItems.CHARGED_AMETHYST, 1 + level.getRandom().nextInt(3)));
        drop(level, pos, new ItemStack(HexItems.QUENCHED_SHARD, 2 + level.getRandom().nextInt(5)));
        if (level.getRandom().nextFloat() < 0.3f) {
            drop(level, pos, new ItemStack(HexBlocks.QUENCHED_ALLAY));
        }

        // 四色启迪原木：随机 2 种各 1-2 个
        Block[] logs = {
            HexBlocks.EDIFIED_LOG_AMETHYST,
            HexBlocks.EDIFIED_LOG_AVENTURINE,
            HexBlocks.EDIFIED_LOG_CITRINE,
            HexBlocks.EDIFIED_LOG_PURPLE
        };
        List<Integer> logIndices = new ArrayList<>();
        for (int i = 0; i < logs.length; i++) {
            logIndices.add(i);
        }
        Collections.shuffle(logIndices, new java.util.Random(level.getRandom().nextLong()));
        for (int i = 0; i < 2; i++) {
            Block log = logs[logIndices.get(i)];
            drop(level, pos, new ItemStack(log, 1 + level.getRandom().nextInt(2)));
        }

        // 3 张不同的远古卷轴
        List<String> ops = new ArrayList<>(List.of(ANCIENT_SCROLL_OPS));
        Collections.shuffle(ops, new java.util.Random(level.getRandom().nextLong()));
        for (int i = 0; i < 3; i++) {
            ItemStack scroll = new ItemStack(HexItems.SCROLL_LARGE);
            scroll = ItemScroll.withPerWorldPattern(scroll, ops.get(i));
            drop(level, pos, scroll);
        }
    }

    private static void drop(ServerLevel level, BlockPos pos, ItemStack stack) {
        Block.popResource(level, pos, stack);
    }
}
