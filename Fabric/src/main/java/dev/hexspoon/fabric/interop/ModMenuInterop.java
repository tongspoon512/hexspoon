package dev.hexspoon.fabric.interop;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.drtheo.spellwheel.client.config.WheelConfigScreen;
import dev.hexspoon.client.gui.HexSpoonConfigScreen;
import dev.hexspoon.fabric.FabricHexSpoonConfig;
import me.shedaniel.autoconfig.AutoConfigClient;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * ModMenu 集成：把 HexSpoon 的配置入口挂到模组列表里（常规设置 / 法术轮盘设置）。
 */
@Environment(EnvType.CLIENT)
public class ModMenuInterop implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new HexSpoonConfigScreen(
                parent,
                () -> AutoConfigClient.getConfigScreen(FabricHexSpoonConfig.class, parent).get(),
                () -> WheelConfigScreen.create(parent)
        );
    }
}
