package pub.pigeon.yggdyy.hexcreating;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlockEntities;
import pub.pigeon.yggdyy.hexcreating.blocks.HexCreatingBlocks;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBoss;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossEntities;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossItems;
import pub.pigeon.yggdyy.hexcreating.items.HexCreatingItems;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * L1 registry holder. Only touched after {@link HexCreatingCompat#isCreateLoaded()} returned true.
 */
public final class HexCreatingRegistration {
    private static final Map<Identifier, Item> BLOCK_ITEMS = new LinkedHashMap<>();
    private static boolean initialized = false;

    private HexCreatingRegistration() {
    }

    public static void registerFluids(BiConsumer<net.minecraft.world.level.material.Fluid, Identifier> r) {
        pub.pigeon.yggdyy.hexcreating.fluids.HexCreatingFluids.registerFluids(r);
    }

    public static void registerFluidTypes(BiConsumer<net.neoforged.neoforge.fluids.FluidType, Identifier> r) {
        pub.pigeon.yggdyy.hexcreating.fluids.HexCreatingFluidTypes.registerFluidTypes(r);
    }

    public static void registerBlocks(BiConsumer<Block, Identifier> r) {
        HexCreatingBlocks.registerBlocks(r);
        HexCreatingBlocks.all().forEach((id, block) -> {
            // 流体块由桶物品处理，不再生成 BlockItem。
            if (block == HexCreatingBlocks.MEDIA) {
                return;
            }
            // 连接器不是普通方块，而是由物品按面逐个放置端子。
            if (block == HexCreatingBlocks.IOTA_WIRE_CONNECTOR) {
                return;
            }
            // Boss 的展示模型方块不生成 BlockItem。
            if (block == HexCreatingBlocks.OVER_THINKING_CORE) {
                return;
            }
            BLOCK_ITEMS.put(id, new BlockItem(block,
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))
                    .useBlockDescriptionPrefix()));
        });
    }

    public static void registerBlockItems(BiConsumer<Item, Identifier> r) {
        BLOCK_ITEMS.forEach((id, item) -> r.accept(item, id));
    }

    public static void registerItems(BiConsumer<Item, Identifier> r) {
        HexCreatingItems.registerItems(r);
        HexCreatingBossItems.registerItems(r);
    }

    public static void registerEntityTypes(BiConsumer<EntityType<?>, Identifier> r) {
        HexCreatingBossEntities.registerEntityTypes(r);
    }

    public static void registerBlockEntities(BiConsumer<BlockEntityType<?>, Identifier> r) {
        HexCreatingBlockEntities.registerBlockEntities(r);
    }

    public static void registerActions(
        BiConsumer<at.petrak.hexcasting.api.casting.ActionRegistryEntry, Identifier> r) {
        pub.pigeon.yggdyy.hexcreating.cast.HexCreatingActions.INSTANCE.register(r);
    }

    public static void registerIotaTypes(
        BiConsumer<at.petrak.hexcasting.api.casting.iota.IotaType<?>, Identifier> r) {
        pub.pigeon.yggdyy.hexcreating.blocks.analytical_engine.InstructionIotaType.register(r);
    }

    public static void addCreativeTab(net.minecraft.world.item.CreativeModeTab.Output output) {
        BLOCK_ITEMS.values().forEach(output::accept);
        HexCreatingItems.all().values().forEach(output::accept);
        output.accept(HexCreatingBossItems.TRUTH_PAGE);
    }

    public static void init() {
        // 幂等保护：无论入口是 Compat.init 还是直接调用，都只初始化一次。
        if (initialized) {
            return;
        }
        initialized = true;
        HexCreatingBoss.setEnabled(true);
        // Create-specific wiring is installed here; this method runs only with Create present.
        HexCreatingCreateIntegration.init();
        pub.pigeon.yggdyy.hexcreating.cast.LogisticsCompat.INSTANCE.register();
    }

    private static ResourceKey<Item> itemKey(String name) {
        return ResourceKey.create(Registries.ITEM, HexCreatingCompat.id(name));
    }
}
