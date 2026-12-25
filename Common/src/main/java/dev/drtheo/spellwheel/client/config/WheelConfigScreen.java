package dev.drtheo.spellwheel.client.config;

import dev.drtheo.spellwheel.client.I18n;
import dev.drtheo.spellwheel.client.ui.WheelScreen;
import dev.drtheo.spellwheel.client.ui.util.Icon;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.FieldBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class WheelConfigScreen {

    private static Set<Icon> suggestions;

    public static Screen create(Screen parent) {
        SpellWheelConfig config = WheelClientConfig.get();

        ConfigBuilder builder = ConfigBuilder.create().setParentScreen(parent)
                .setTitle(I18n.Config.title());

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();
        ConfigCategory category = builder.getOrCreateCategory(I18n.Config.category());

        FieldBuilder<?, ?, ?> entry;

        category.addEntry(
                entryBuilder.startBooleanToggle(I18n.Config.entry("compact"), config.compact)
                        .setDefaultValue(SpellWheelConfig.COMPACT_DEFAULT)
                        .setSaveConsumer(b -> config.compact = b)
                        .build()
        );

        category.addEntry(
                entryBuilder.startBooleanToggle(I18n.Config.entry("open_last"), config.openLast)
                        .setDefaultValue(SpellWheelConfig.OPEN_LAST_DEFAULT)
                        .setSaveConsumer(b -> config.openLast = b)
                        .build()
        );

        category.addEntry(
                entryBuilder.startBooleanToggle(I18n.Config.entry("item_hints"), config.itemHints)
                        .setDefaultValue(SpellWheelConfig.ITEM_HINTS_DEFAULT)
                        .setSaveConsumer(b -> config.itemHints = b)
                        .build()
        );

        category.addEntry(
                entryBuilder.startBooleanToggle(I18n.Config.entry("prefer_hash"), config.preferHash)
                        .setDefaultValue(SpellWheelConfig.PREFER_HASH_DEFAULT)
                        .setSaveConsumer(b -> config.preferHash = b)
                        .build()
        );

        category.addEntry(
                entryBuilder.startBooleanToggle(I18n.Config.entry("allow_empty"), config.allowEmpty)
                        .setDefaultValue(SpellWheelConfig.ALLOW_EMPTY_DEFAULT)
                        .setSaveConsumer(b -> config.allowEmpty = b)
                        .build()
        );

        category.addEntry(
                entryBuilder.startEnumSelector(I18n.Config.entry("display_mode"), SpellWheelConfig.DisplayMode.class, config.displayMode)
                        .setDefaultValue(SpellWheelConfig.DISPLAY_MODE_DEFAULT)
                        .setSaveConsumer(e -> config.displayMode = e)
                        .build()
        );

        SubCategoryBuilder sub = entryBuilder.startSubCategory(I18n.Config.category("outer"));

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("outer", "spread"), config.outer.spread)
                        .setDefaultValue(SpellWheelConfig.OUTER_RING_SPREAD_DEFAULT)
                        .setSaveConsumer(f -> config.outer.spread = f)
                        .build()
        );

        sub.add(
                entryBuilder.startIntSlider(I18n.Config.entry("outer", "size"), config.outer.size, 0, 256)
                        .setDefaultValue(SpellWheelConfig.OUTER_RING_SIZE_DEFAULT)
                        .setSaveConsumer(i -> config.outer.size = i)
                        .build()
        );

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("outer", "inner_radius"), config.outer.innerRadius)
                        .setMin(0).setMax(359)
                        .setDefaultValue(SpellWheelConfig.OUTER_RING_INNER_RADIUS_DEFAULT)
                        .setSaveConsumer(i -> config.outer.innerRadius = i)
                        .build()
        );

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("outer", "outer_radius"), config.outer.outerRadius)
                        .setMin(0).setMax(359)
                        .setDefaultValue(SpellWheelConfig.OUTER_RING_OUTER_RADIUS_DEFAULT)
                        .setSaveConsumer(i -> config.outer.outerRadius = i)
                        .build()
        );

        category.addEntry(sub.build());
        sub = entryBuilder.startSubCategory(I18n.Config.category("inner"));

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("inner", "spread"), config.inner.spread)
                        .setDefaultValue(SpellWheelConfig.INNER_RING_SPREAD_DEFAULT)
                        .setSaveConsumer(f -> config.inner.spread = f)
                        .build()
        );

        sub.add(
                entryBuilder.startIntSlider(I18n.Config.entry("inner", "size"), config.inner.size, 0, 256)
                        .setDefaultValue(SpellWheelConfig.INNER_RING_SIZE_DEFAULT)
                        .setSaveConsumer(i -> config.inner.size = i)
                        .build()
        );

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("inner", "inner_radius"), config.inner.innerRadius)
                        .setMin(0).setMax(359)
                        .setDefaultValue(SpellWheelConfig.INNER_RING_INNER_RADIUS_DEFAULT)
                        .setSaveConsumer(i -> config.inner.innerRadius = i)
                        .build()
        );

        sub.add(
                entryBuilder.startFloatField(I18n.Config.entry("inner", "outer_radius"), config.inner.outerRadius)
                        .setMin(0).setMax(359)
                        .setDefaultValue(SpellWheelConfig.INNER_RING_OUTER_RADIUS_DEFAULT)
                        .setSaveConsumer(i -> config.inner.outerRadius = i)
                        .build()
        );

        category.addEntry(sub.build());

        Set<Icon> suggestions = getSuggestions();

        Map<String, Icon> namedInitial = new LinkedHashMap<>();
        config.icons.forEach((key, value) -> {
            Icon icon = WheelClientConfig.parseIcon(value);
            namedInitial.put(key, icon != null ? icon : WheelScreen.DEFAULT_ICON);
        });

        category.addEntry(
                MapBuilder.<String, Icon>create()
                        .name(I18n.Config.entry("icons", "named"))
                        .initial(namedInitial)
                        .newRow(() -> new MapEntry<>("", WheelScreen.DEFAULT_ICON))
                        .keyWidget((label, value, saveConsumer) ->
                                entryBuilder.startStrField(label, value == null ? "" : value)
                                        .setSaveConsumer(saveConsumer)
                                        .build())
                        .valueWidget(IconDropdown.factory(suggestions))
                        .saveConsumer(entries -> saveNamedIcons(config, entries))
                        .keyLabel(I18n.Config.entry("icons", "key"))
                        .valueLabel(I18n.Config.entry("icons", "value"))
                        .rowLabel(e -> Component.literal(e.key()))
                        .build()
        );

        Map<Integer, Icon> hashInitial = new LinkedHashMap<>();
        config.hashIcons.forEach((key, value) -> {
            try {
                Icon icon = WheelClientConfig.parseIcon(value);
                hashInitial.put(Integer.parseInt(key), icon != null ? icon : WheelScreen.DEFAULT_ICON);
            } catch (NumberFormatException ignored) {
            }
        });

        category.addEntry(
                MapBuilder.<Integer, Icon>create()
                        .name(I18n.Config.entry("icons", "hash"))
                        .initial(hashInitial)
                        .newRow(() -> new MapEntry<>(0, WheelScreen.DEFAULT_ICON))
                        .keyWidget((label, value, saveConsumer) ->
                                entryBuilder.startIntField(label, value == null ? 0 : value)
                                        .setSaveConsumer(saveConsumer)
                                        .build())
                        .valueWidget(IconDropdown.factory(suggestions))
                        .saveConsumer(entries -> saveHashIcons(config, entries))
                        .keyLabel(I18n.Config.entry("icons", "key"))
                        .valueLabel(I18n.Config.entry("icons", "value"))
                        .rowLabel(e -> Component.literal(IconDropdown.formatIcon(e.value())))
                        .build()
        );

        builder.setSavingRunnable(() -> {
            config.validate();
            WheelClientConfig.saveAndInvalidate();
        });
        return builder.build();
    }

    private static void saveNamedIcons(SpellWheelConfig config, List<MapEntry<String, Icon>> entries) {
        config.icons.clear();
        for (MapEntry<String, Icon> entry : entries) {
            if (entry.key() == null || entry.value() == null) continue;
            config.icons.put(entry.key(), WheelClientConfig.formatIcon(entry.value()));
        }
    }

    private static void saveHashIcons(SpellWheelConfig config, List<MapEntry<Integer, Icon>> entries) {
        Map<String, String> invalid = new LinkedHashMap<>();
        config.hashIcons.forEach((key, value) -> {
            try {
                Integer.parseInt(key);
            } catch (NumberFormatException e) {
                invalid.put(key, value);
            }
        });

        config.hashIcons.clear();
        config.hashIcons.putAll(invalid);
        for (MapEntry<Integer, Icon> entry : entries) {
            if (entry.key() == null || entry.value() == null) continue;
            config.hashIcons.put(String.valueOf(entry.key()), WheelClientConfig.formatIcon(entry.value()));
        }
    }

    private static Set<Icon> getSuggestions() {
        if (suggestions != null) {
            return suggestions;
        }

        Set<Icon> result = new LinkedHashSet<>();

        Minecraft.getInstance().getResourceManager().listResources("textures",
                loc -> loc.getPath().endsWith(".png")).forEach(
                        (loc, resource) -> result.add(Icon.Sprite.fromShort(loc)));

        BuiltInRegistries.ITEM.stream().map(Icon.Item::new).forEach(result::add);

        suggestions = result;
        return result;
    }
}
