package dev.hexspoon.logistics;

import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 在普通 FriendlyByteBuf 通道里传输物品栈：发送端与接收端各自用本地注册表做 NBT 编解码。
 */
public final class ItemStackCodec {
    private ItemStackCodec() {
    }

    public static List<EncodedStock> encodeAll(List<StockEntry> entries, HolderLookup.Provider registries) {
        List<EncodedStock> encoded = new ArrayList<>(entries.size());
        for (StockEntry entry : entries) {
            if (entry.stack().isEmpty() || entry.count() <= 0) {
                continue;
            }
            CompoundTag tag = encode(entry.stack(), registries);
            if (!tag.isEmpty()) {
                encoded.add(new EncodedStock(tag, entry.count()));
            }
        }
        return encoded;
    }

    public static CompoundTag encode(ItemStack stack, HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty()) {
            return new CompoundTag();
        }
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        DataResult<Tag> result = ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack);
        Tag tag = result.result().orElse(null);
        return tag instanceof CompoundTag compound ? compound : new CompoundTag();
    }

    public static ItemStack decode(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null || tag.isEmpty()) {
            return ItemStack.EMPTY;
        }
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        return ItemStack.OPTIONAL_CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
    }
}
