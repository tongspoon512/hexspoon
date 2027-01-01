package pub.pigeon.yggdyy.hexcreating.boss;

import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.sanity.SanityManager;
import dev.hexspoon.sanity.SanityTruthVerse;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/**
 * 真理之册页：Boss 固定掉落 1 张，页脚带一句随机斜体呓语。
 * <ul>
 *     <li>铁砧写描述：1 级经验、不消耗册页（原有规则不变）。</li>
 *     <li>潜行右键（另一手持单个物品）：消耗本页与 3 级经验，将呓语词条铭刻到该物品。</li>
 *     <li>潜行右键（另一手为空）：消耗本页与 10 级经验，参悟真理永久提升理智上限（有封顶）。</li>
 * </ul>
 */
public class ItemTruthPage extends Item {
    public static final int VERSE_COUNT = 12;
    private static final String VERSE_TAG = "verse";

    public ItemTruthPage(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        if (!stack.has(DataComponents.LORE)) {
            int verse = verseOf(stack, -1);
            if (verse >= 0) {
                tooltip.accept(HexCreatingBossAnvil.verseLine(verse));
            }
        }
        tooltip.accept(Component.translatable("hexcreating.truth_page.hint.imprint")
            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tooltip.accept(Component.translatable("hexcreating.truth_page.hint.attune")
            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack other = sp.getItemInHand(otherHand);
        ItemStack page = sp.getItemInHand(hand);
        return other.isEmpty() ? doAttune(sp, page) : doImprint(sp, page, other);
    }

    private InteractionResult doImprint(ServerPlayer sp, ItemStack page, ItemStack target) {
        if (target.getCount() != 1) {
            sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.imprint.single_only"));
            return InteractionResult.SUCCESS;
        }
        if (!sp.isCreative() && sp.experienceLevel < 3) {
            sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.imprint.no_xp", 3));
            return InteractionResult.SUCCESS;
        }
        int verse = verseOf(page, -1);
        if (verse < 0) {
            verse = sp.getRandom().nextInt(VERSE_COUNT);
        }
        SanityTruthVerse.imprint(target, verse);
        if (!sp.isCreative()) {
            sp.giveExperienceLevels(-3);
            page.shrink(1);
        }
        ServerLevel level = sp.level();
        level.playSound(null, sp.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.3f);
        level.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.3, sp.getZ(), 24, 0.4, 0.3, 0.4, 0.02);
        sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.imprint.success",
            Component.translatable("hexcreating.truth_verse.name." + verse)));
        return InteractionResult.SUCCESS;
    }

    private InteractionResult doAttune(ServerPlayer sp, ItemStack page) {
        var cfg = HexSpoonConfig.server().sanity();
        double before = SanityManager.getTruthSanityBonus(sp);
        if (before >= cfg.getTruthSanityBonusCap() - 1e-4) {
            sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.attune.cap"));
            return InteractionResult.SUCCESS;
        }
        if (!sp.isCreative() && sp.experienceLevel < 10) {
            sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.imprint.no_xp", 10));
            return InteractionResult.SUCCESS;
        }
        if (!SanityManager.addTruthSanityBonus(sp)) {
            sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.attune.cap"));
            return InteractionResult.SUCCESS;
        }
        if (!sp.isCreative()) {
            sp.giveExperienceLevels(-10);
            page.shrink(1);
        }
        double after = SanityManager.getTruthSanityBonus(sp);
        ServerLevel level = sp.level();
        level.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.1f);
        level.sendParticles(ParticleTypes.SOUL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 30, 0.4, 0.6, 0.4, 0.02);
        sp.sendOverlayMessage(Component.translatable("hexcreating.truth_page.attune.success",
            String.format("%.1f", after - before), String.format("%.1f", after)));
        return InteractionResult.SUCCESS;
    }

    public static int verseOf(ItemStack stack, int fallback) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return fallback;
        }
        return data.copyTag().getIntOr(VERSE_TAG, fallback);
    }

    public static ItemStack createPageStack(ServerLevel level, int forcedVerse) {
        int verse = forcedVerse >= 0 && forcedVerse < VERSE_COUNT
            ? forcedVerse : level.getRandom().nextInt(VERSE_COUNT);
        ItemStack stack = new ItemStack(HexCreatingBossItems.TRUTH_PAGE);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(VERSE_TAG, verse));
        stack.set(DataComponents.LORE, new ItemLore(List.of(HexCreatingBossAnvil.verseLine(verse))));
        return stack;
    }
}
