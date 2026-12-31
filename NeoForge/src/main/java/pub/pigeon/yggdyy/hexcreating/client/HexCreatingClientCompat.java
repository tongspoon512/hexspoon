package pub.pigeon.yggdyy.hexcreating.client;

import pub.pigeon.yggdyy.hexcreating.HexCreatingCompat;

/**
 * L0 client gate. Must not import any Create class.
 */
public final class HexCreatingClientCompat {
    private static boolean initialized = false;

    private HexCreatingClientCompat() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!HexCreatingCompat.isCreateLoaded()) {
            return;
        }
        HexCreatingPonder.register();
        HexCreatingClientRegistration.registerScryingLens();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
            e -> HexCreatingBossPonderClient.tick(net.minecraft.client.Minecraft.getInstance()));
    }

    /**
     * 流体贴图必须在 RegisterFluidModelsEvent 里注册，否则媒质/灵魂液会渲染成缺失贴图。
     */
    public static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        if (!HexCreatingCompat.isCreateLoaded()) {
            return;
        }
        HexCreatingClientRegistration.registerFluidModels(event);
    }

    public static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        if (!HexCreatingCompat.isCreateLoaded()) {
            return;
        }
        HexCreatingClientRegistration.registerRenderers(event);
    }
}
