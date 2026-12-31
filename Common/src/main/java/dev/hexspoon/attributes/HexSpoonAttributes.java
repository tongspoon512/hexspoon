package dev.hexspoon.attributes;

import dev.hexspoon.HexSpoon;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * HexSpoon 注册的原版属性：
 * <ul>
 *   <li>{@code hexspoon:sanity}：当前理智值（按 0.1 量化同步，可被属性修饰符影响）</li>
 *   <li>{@code hexspoon:sanity_max}：理智上限（基础值取服务端配置 maxValue，修饰符叠加其上）</li>
 *   <li>{@code hexspoon:grid_spacing}：咒术网格间距（0.5–2.0）</li>
 * </ul>
 */
public class HexSpoonAttributes {
    private static final Map<Identifier, Attribute> ATTRIBUTES = new LinkedHashMap<>();

    public static final Attribute SANITY = make("sanity", ranged(
        "hexspoon.attributes.sanity", 100.0, 0.0, 10000.0));
    public static final Attribute SANITY_MAX = make("sanity_max", ranged(
        "hexspoon.attributes.sanity_max", 100.0, 1.0, 10000.0));
    public static final Attribute GRID_SPACING = make("grid_spacing", ranged(
        "hexspoon.attributes.grid_spacing", 1.0, 0.5, 2.0));

    private static Attribute ranged(String descriptionId, double defaultValue, double min, double max) {
        RangedAttribute attr = new RangedAttribute(descriptionId, defaultValue, min, max);
        attr.setSyncable(true);
        return attr;
    }

    private static <T extends Attribute> T make(String id, T attr) {
        Identifier key = Identifier.fromNamespaceAndPath(HexSpoon.MOD_ID, id);
        Attribute old = ATTRIBUTES.put(key, attr);
        if (old != null) {
            throw new IllegalArgumentException("Duplicate attribute id " + id);
        }
        return attr;
    }

    public static void register(BiConsumer<Attribute, Identifier> r) {
        for (var e : ATTRIBUTES.entrySet()) {
            r.accept(e.getValue(), e.getKey());
        }
    }

    public static Holder<Attribute> holder(Attribute attr) {
        return BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attr);
    }
}
