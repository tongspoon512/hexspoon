package dev.drtheo.spellwheel.client;

import dev.drtheo.spellwheel.client.config.WheelClientConfig;
import dev.drtheo.spellwheel.client.ui.WheelScreen;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;

public final class SpellWheelClient {

    private SpellWheelClient() {
    }

    public static void init(Path configDir) {
        WheelClientConfig.init(configDir);
    }

    public static void tryOpenWheel(Minecraft client) {
        if (client.player == null) {
            return;
        }

        WheelScreen.tryCreate(client).ifPresent(client::setScreen);
    }
}
