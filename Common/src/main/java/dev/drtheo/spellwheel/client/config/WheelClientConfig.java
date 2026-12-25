package dev.drtheo.spellwheel.client.config;

import at.petrak.hexcasting.common.lib.HexItems;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import dev.drtheo.spellwheel.client.util.SpellbookUtil;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import dev.hexspoon.api.HexSpoonConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 客户端配置访问与图标解析缓存。
 *
 * 配置数据本身位于 {@link SpellWheelConfig}（挂在 HexSpoon 的 client 配置下），
 * 这里只负责图标字符串 <-> {@link Icon} 的转换、缓存以及保存。
 */
public final class WheelClientConfig {

    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static final Map<Integer, Icon> HASH_ICONS = new HashMap<>();
    private static boolean loaded;

    private WheelClientConfig() {
    }

    public static void init(Path configDir) {
        SpellWheelConfig config = HexSpoonConfig.client().spellWheel();
        boolean changed = SpellWheelConfigMigration.migrate(config, configDir);
        invalidate();
        if (changed) {
            HexSpoonConfig.client().save();
        }
    }

    public static SpellWheelConfig get() {
        SpellWheelConfig config = HexSpoonConfig.client().spellWheel();
        if (config == null) {
            config = new SpellWheelConfig();
        }
        if (!loaded) {
            invalidate();
        }
        return config;
    }

    public static void invalidate() {
        ICONS.clear();
        HASH_ICONS.clear();

        SpellWheelConfig config = HexSpoonConfig.client().spellWheel();
        if (config != null) {
            config.validate();
            for (Map.Entry<String, String> entry : config.icons.entrySet()) {
                Icon icon = parseIcon(entry.getValue());
                if (icon != null) {
                    ICONS.put(entry.getKey(), icon);
                }
            }
            for (Map.Entry<String, String> entry : config.hashIcons.entrySet()) {
                try {
                    Icon icon = parseIcon(entry.getValue());
                    if (icon != null) {
                        HASH_ICONS.put(Integer.parseInt(entry.getKey()), icon);
                    }
                } catch (NumberFormatException ignored) {
                    // 非整数 key 不参与查找，但保留在配置里
                }
            }
        }
        loaded = true;
    }

    public static @Nullable Icon parseIcon(@Nullable String raw) {
        if (raw == null) return null;
        String value = raw.trim();

        if (value.startsWith("item:")) {
            Identifier id = Identifier.tryParse(value.substring("item:".length()));
            if (id == null) return null;

            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) return null;

            return new Icon.Item(item);
        } else if (value.startsWith("sprite:")) {
            Identifier id = Identifier.tryParse(value.substring("sprite:".length()));
            return id == null ? null : Icon.Sprite.fromShort(id);
        }

        return null;
    }

    public static String formatIcon(@Nullable Icon icon) {
        if (icon instanceof Icon.Item item) {
            if (item.stack().isEmpty()) {
                return "item:minecraft:air";
            }

            Identifier id = BuiltInRegistries.ITEM.getKey(item.stack().getItem());
            return "item:" + id;
        }

        if (icon instanceof Icon.Sprite sprite) {
            return "sprite:" + sprite.path();
        }

        return "";
    }

    public static Icon getIconOr(@Nullable Component name, Icon def) {
        Icon icon = nameIcon(name);
        return icon != null ? icon : def;
    }

    public static Icon getIconOr(int hash, Icon def) {
        Icon icon = HASH_ICONS.get(hash);
        return icon != null ? icon : def;
    }

    public static Icon getIconOr(@Nullable Component name, int hash, Icon def) {
        if (preferHash()) {
            Icon icon = HASH_ICONS.get(hash);
            if (icon != null) return icon;
            return getIconOr(name, def);
        }

        Icon icon = nameIcon(name);
        if (icon != null) return icon;
        return getIconOr(hash, def);
    }

    public static Icon getIconOr(@Nullable Component name, @Nullable CompoundTag tag, Icon def) {
        if (preferHash()) {
            if (tag != null) {
                Icon icon = HASH_ICONS.get(tag.hashCode());
                if (icon != null) return icon;
            }
            return getIconOr(name, def);
        }

        Icon icon = nameIcon(name);
        if (icon != null) return icon;
        if (tag != null) {
            Icon hashIcon = HASH_ICONS.get(tag.hashCode());
            if (hashIcon != null) return hashIcon;
        }
        return def;
    }

    public static Icon getIconOr(ItemStack stack, Icon def) {
        CompoundTag tag = HexItems.SPELLBOOK.readIotaTag(stack);
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return getIconOr(name, tag, def);
    }

    private static @Nullable Icon nameIcon(@Nullable Component name) {
        if (name == null) return null;
        return ICONS.get(name.getString());
    }

    private static boolean preferHash() {
        return get().preferHash;
    }

    public static boolean setIcon(ItemStack stack, int page, Icon icon) {
        SpellWheelConfig config = get();

        if (config.preferHash || stack.get(DataComponents.CUSTOM_NAME) == null) {
            CompoundTag tag = SpellbookUtil.getPageIota(stack, page);

            if (tag != null) {
                config.hashIcons.put(String.valueOf(tag.hashCode()), formatIcon(icon));
                saveAndInvalidate();
                return true;
            }
        }

        Component component = SpellbookUtil.getPageName(stack, page);
        if (component == null) return false;

        setIcon(component, icon);
        return true;
    }

    public static void setIcon(Component name, Icon icon) {
        SpellWheelConfig config = get();
        config.icons.put(name.getString(), formatIcon(icon));
        saveAndInvalidate();
    }

    public static void saveAndInvalidate() {
        invalidate();
        HexSpoonConfig.client().save();
    }
}
