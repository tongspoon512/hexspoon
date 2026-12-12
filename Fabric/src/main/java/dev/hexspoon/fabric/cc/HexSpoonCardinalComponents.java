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

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        // 死亡时清空排队咒术，但保留已购买的槽位（重生事件中单独复制 owned）
        registry.registerForPlayers(CASSETTES, CCCassettes::new, RespawnCopyStrategy.NEVER_COPY);
    }
}
