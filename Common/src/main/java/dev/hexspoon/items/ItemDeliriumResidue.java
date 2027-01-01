package dev.hexspoon.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;
import java.util.function.Consumer;

/** 妄思残质：低理智心魔崩散后掉落的材料，可浓缩为媒质或炼制宁神药剂。 */
public class ItemDeliriumResidue extends Item {
    public ItemDeliriumResidue(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.hexspoon.delirium_residue.tooltip")
            .withStyle(ChatFormatting.GRAY));
    }
}
