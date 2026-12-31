package dev.hexspoon.items;

import dev.hexspoon.sanity.SanityManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * 理智消耗品：禁忌灵魂液（爆发回复 + 易感期）与宁神药剂（自然恢复翻倍 + 清除易感期）。
 */
public class ItemSanityConsumable extends Item {
    public enum Kind {
        SOUL_ELIXIR,
        CALMING_POTION
    }

    private final Kind kind;

    public ItemSanityConsumable(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        boolean ok = kind == Kind.SOUL_ELIXIR
            ? SanityManager.consumeSoulElixir(serverPlayer)
            : SanityManager.consumeCalmingPotion(serverPlayer);
        if (!ok) {
            return InteractionResult.PASS;
        }
        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.WITCH_DRINK,
            SoundSource.PLAYERS, 0.8f, 1.0f);
        if (!serverPlayer.isCreative()) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
        Consumer<Component> tooltip, TooltipFlag advanced) {
        String key = kind == Kind.SOUL_ELIXIR
            ? "item.hexspoon.soul_elixir.tooltip"
            : "item.hexspoon.calming_potion.tooltip";
        tooltip.accept(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
