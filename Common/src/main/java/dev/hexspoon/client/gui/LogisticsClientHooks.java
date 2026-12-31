package dev.hexspoon.client.gui;

import dev.hexspoon.logistics.EncodedStock;
import dev.hexspoon.logistics.ItemStackCodec;
import dev.hexspoon.logistics.StockEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 客户端物流界面入口：仅在客户端消息处理中调用。
 */
public final class LogisticsClientHooks {
    private LogisticsClientHooks() {
    }

    public static void openDispatch(UUID networkId, String address, int contributingLinks,
        List<EncodedStock> stocks) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new LogisticsDispatchScreen(networkId, address, contributingLinks, decode(stocks)));
    }

    public static void updateStock(UUID networkId, int contributingLinks, List<EncodedStock> stocks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LogisticsDispatchScreen screen) {
            screen.applyStock(networkId, contributingLinks, decode(stocks));
        }
    }

    private static List<StockEntry> decode(List<EncodedStock> stocks) {
        Minecraft mc = Minecraft.getInstance();
        HolderLookup.Provider registries = mc.level != null ? mc.level.registryAccess() : null;
        if (registries == null) {
            return List.of();
        }
        List<StockEntry> entries = new ArrayList<>(stocks.size());
        for (EncodedStock stock : stocks) {
            ItemStack stack = ItemStackCodec.decode(stock.tag(), registries);
            if (!stack.isEmpty() && stock.count() > 0) {
                entries.add(new StockEntry(stack, stock.count()));
            }
        }
        return entries;
    }
}
