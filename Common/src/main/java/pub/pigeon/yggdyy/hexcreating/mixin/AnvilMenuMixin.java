package pub.pigeon.yggdyy.hexcreating.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBoss;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossAnvil;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBossItems;

/**
 * 铁砧第一格放真理之册页、第二格放任意物品时，为物品追加斜体描述（优先命名框文字，其次册页呓语），
 * 固定消耗 1 级经验、不消耗册页。
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Shadow
    private int repairItemCountCost;

    @Shadow
    private String itemName;

    @Shadow
    @Final
    private DataSlot cost;

    @Shadow
    public abstract int getCost();

    @Shadow
    public abstract void createResult();

    @Inject(method = "createResult", at = @At("RETURN"))
    private void hexcreating$applyTruthPage(CallbackInfo ci) {
        if (!HexCreatingBoss.isEnabled()) {
            return;
        }
        AnvilMenu self = (AnvilMenu) (Object) this;
        ItemStack first = self.getSlot(0).getItem();
        ItemStack second = self.getSlot(1).getItem();
        if (first.getItem() != HexCreatingBossItems.TRUTH_PAGE || second.isEmpty()) {
            return;
        }
        Component line;
        String nbtText;
        if (itemName != null && !itemName.isBlank()) {
            line = Component.literal(itemName)
                .withStyle(ChatFormatting.ITALIC)
                .withColor(0xB56BFF);
            nbtText = itemName;
        } else {
            int verse = HexCreatingBossAnvil.verseFromPage(first, RandomSource.create());
            line = HexCreatingBossAnvil.verseLine(verse);
            nbtText = "hexcreating.truth_page.verse." + verse;
        }
        ItemStack result = second.copyWithCount(1);
        HexCreatingBossAnvil.applyLore(result, line, nbtText);
        self.getSlot(2).set(result);
        cost.set(1);
        repairItemCountCost = 0;
    }

    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    private void hexcreating$takeTruthPage(Player playerTaking, ItemStack stack, CallbackInfo ci) {
        if (!HexCreatingBoss.isEnabled()) {
            return;
        }
        AnvilMenu self = (AnvilMenu) (Object) this;
        ItemStack first = self.getSlot(0).getItem();
        // 原版在调用 onTake 之前已经把结果槽清空，不能读 getSlot(2)，必须检查传进来的 stack 参数。
        if (first.getItem() != HexCreatingBossItems.TRUTH_PAGE
            || !HexCreatingBossAnvil.hasTruthLore(stack)) {
            return;
        }
        if (!playerTaking.hasInfiniteMaterials()) {
            playerTaking.giveExperienceLevels(-1);
        }
        // 只消耗第二格的基底物品 1 个，第一格真理之册页原样保留。
        self.getSlot(1).remove(1);
        self.getSlot(2).set(ItemStack.EMPTY);
        cost.set(0);
        repairItemCountCost = 0;
        if (!playerTaking.level().isClientSide()) {
            playerTaking.level().playSound(null, playerTaking.blockPosition(),
                SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        createResult();
        cost.set(0);
        ci.cancel();
    }
}
