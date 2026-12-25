package dev.drtheo.spellwheel.client.config;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

@FunctionalInterface
public interface MapEntryWidgetFactory<T> {
    AbstractConfigListEntry<?> create(
        Component label,
        T value,
        Consumer<T> saveConsumer
    );
}
