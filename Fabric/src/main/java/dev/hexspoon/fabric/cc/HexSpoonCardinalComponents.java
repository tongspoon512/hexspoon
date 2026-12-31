package dev.hexspoon.fabric.cc;

import net.minecraft.resources.Identifier;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

/**
 * HexSpoon 在 Fabric 端注册的玩家组件。
 */
public class HexSpoonCardinalComponents implements EntityComponentInitializer {
    public static final ComponentKey<CCCassettes> CASSETTES = ComponentRegistry.getOrCreate(
        Identifier.fromNamespaceAndPath("hexcassettes", "cassettes"), CCCassettes.class);

    public static final ComponentKey<CCGridSpacing> GRID_SPACING = ComponentRegistry.getOrCreate(
        Identifier.fromNamespaceAndPath("hexspoon", "grid_spacing"), CCGridSpacing.class);

    public static final ComponentKey<CCSanity> SANITY = ComponentRegistry.getOrCreate(
        Identifier.fromNamespaceAndPath("hexspoon", "sanity"), CCSanity.class);

    public static final ComponentKey<CCLogisticsBinding> LOGISTICS_BINDING = ComponentRegistry.getOrCreate(
        Identifier.fromNamespaceAndPath("hexspoon", "logistics_binding"), CCLogisticsBinding.class);

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        // 死亡时清空排队咒术，但保留已购买的槽位（重生事件中单独复制 owned）
        registry.registerForPlayers(CASSETTES, CCCassettes::new, RespawnCopyStrategy.NEVER_COPY);
        // 玩家个人咒术网格间距随玩家数据保存，死亡重生后保留
        registry.registerForPlayers(GRID_SPACING, CCGridSpacing::new, RespawnCopyStrategy.ALWAYS_COPY);
        // 理智值随玩家数据保存；死亡后由 SanityManager 在复活 tick 统一按配置恢复
        registry.registerForPlayers(SANITY, CCSanity::new, RespawnCopyStrategy.ALWAYS_COPY);
        // 物流网络绑定随玩家数据保存，死亡重生后保留
        registry.registerForPlayers(LOGISTICS_BINDING, CCLogisticsBinding::new, RespawnCopyStrategy.ALWAYS_COPY);
    }
}
