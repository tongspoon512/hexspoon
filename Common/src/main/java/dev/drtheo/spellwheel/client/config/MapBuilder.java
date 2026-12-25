package dev.drtheo.spellwheel.client.config;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.entries.MultiElementListEntry;
import me.shedaniel.clothconfig2.gui.entries.NestedListListEntry;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class MapBuilder<K, V> {
    private Component name = Component.literal("Map");
    private List<MapEntry<K, V>> initial = new ArrayList<>();
    private MapEntryWidgetFactory<K> keyWidget;
    private MapEntryWidgetFactory<V> valueWidget;
    private Consumer<List<MapEntry<K, V>>> saveConsumer = ignored -> {};
    private Supplier<MapEntry<K, V>> newRowSupplier;

    private Component keyLabel = Component.literal("Key");
    private Component valueLabel = Component.literal("Value");
    private Function<MapEntry<K, V>, Component> rowLabel = e -> Component.literal("Entry");

    private boolean expanded = true;
    private boolean alwaysRequireRestart = false;
    private boolean addButtonEnabled = true;
    private boolean deleteButtonEnabled = true;

    private MapBuilder() {}

    public static <K, V> MapBuilder<K, V> create() {
        return new MapBuilder<>();
    }

    public MapBuilder<K, V> name(Component name) {
        this.name = Objects.requireNonNull(name);
        return this;
    }

    public MapBuilder<K, V> initial(Map<K, V> values) {
        this.initial = new ArrayList<>();
        values.forEach((k, v) -> this.initial.add(new MapEntry<>(k, v)));
        return this;
    }

    public MapBuilder<K, V> initialEntries(List<MapEntry<K, V>> values) {
        this.initial = new ArrayList<>(values);
        return this;
    }

    public MapBuilder<K, V> keyWidget(MapEntryWidgetFactory<K> factory) {
        this.keyWidget = Objects.requireNonNull(factory);
        return this;
    }

    public MapBuilder<K, V> valueWidget(MapEntryWidgetFactory<V> factory) {
        this.valueWidget = Objects.requireNonNull(factory);
        return this;
    }

    public MapBuilder<K, V> saveConsumer(Consumer<List<MapEntry<K, V>>> consumer) {
        this.saveConsumer = Objects.requireNonNull(consumer);
        return this;
    }

    public MapBuilder<K, V> saveTo(Map<K, V> target) {
        Objects.requireNonNull(target);
        this.saveConsumer = entries -> {
            target.clear();
            for (MapEntry<K, V> entry : entries) {
                target.put(entry.key(), entry.value());
            }
        };
        return this;
    }

    public MapBuilder<K, V> newRow(Supplier<MapEntry<K, V>> supplier) {
        this.newRowSupplier = Objects.requireNonNull(supplier);
        return this;
    }

    public MapBuilder<K, V> keyLabel(Component label) {
        this.keyLabel = label;
        return this;
    }

    public MapBuilder<K, V> valueLabel(Component label) {
        this.valueLabel = label;
        return this;
    }

    public MapBuilder<K, V> rowLabel(Function<MapEntry<K, V>, Component> label) {
        this.rowLabel = label;
        return this;
    }

    public MapBuilder<K, V> rowLabel(Component label) {
        this.rowLabel = e -> label;
        return this;
    }

    public MapBuilder<K, V> expanded(boolean expanded) {
        this.expanded = expanded;
        return this;
    }

    public MapBuilder<K, V> alwaysRequireRestart(boolean value) {
        this.alwaysRequireRestart = value;
        return this;
    }

    public MapBuilder<K, V> addButtonEnabled(boolean value) {
        this.addButtonEnabled = value;
        return this;
    }

    public MapBuilder<K, V> deleteButtonEnabled(boolean value) {
        this.deleteButtonEnabled = value;
        return this;
    }

    public AbstractConfigListEntry<?> build() {
        Objects.requireNonNull(keyWidget);
        Objects.requireNonNull(valueWidget);

        ConfigEntryBuilder entryBuilder = ConfigEntryBuilder.create();

        Supplier<List<MapEntry<K, V>>> valuesSupplier = () -> cloneRows(initial);

        return new NestedListListEntry<MapEntry<K, V>, MultiElementListEntry<MapEntry<K, V>>>(
            name,
            cloneRows(initial),
            false,
            Optional::empty,
            saveConsumer,
            valuesSupplier,
            entryBuilder.getResetButtonKey(),
            addButtonEnabled,
            deleteButtonEnabled,
            (row, nested) -> createRow(row)
        );
    }

    private MultiElementListEntry<MapEntry<K, V>> createRow(MapEntry<K, V> row) {
        if (row == null) {
            row = newRowSupplier != null
                ? Objects.requireNonNull(newRowSupplier.get(), "newRowSupplier returned null")
                : defaultRow();
        }

        MapEntry<K, V> mutableRow = row;

        AbstractConfigListEntry<?> keyEntry = keyWidget.create(
            keyLabel,
            mutableRow.key(),
            mutableRow::key
        );

        AbstractConfigListEntry<?> valueEntry = valueWidget.create(
            valueLabel,
            mutableRow.value(),
            mutableRow::value
        );

        return new MultiElementListEntry<>(
            rowLabel.apply(mutableRow),
            mutableRow,
            List.of(keyEntry, valueEntry),
            alwaysRequireRestart
        );
    }

    private MapEntry<K, V> defaultRow() {
        return new MapEntry<>(null, null);
    }

    private static <K, V> List<MapEntry<K, V>> cloneRows(List<MapEntry<K, V>> source) {
        List<MapEntry<K, V>> copy = new ArrayList<>(source.size());

        for (MapEntry<K, V> entry : source) {
            copy.add(new MapEntry<>(entry.key(), entry.value()));
        }

        return copy;
    }
}
