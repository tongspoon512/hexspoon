package dev.hexspoon.mixin;

import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell;
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField;
import dev.hexspoon.api.HexSpoonConfig;
import dev.hexspoon.curse.CurseStrikeManager;
import dev.hexspoon.sanity.SanityManager;
import dev.hexspoon.sanity.SanityTruthVerse;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 无下限「领域展开」锁定与理智「失神」锁定期间，被锁定的玩家无法施放任何法术。
 * <p>
 * 另实现「濒裂狂喜」：濒裂阶段且未失神时，玩家通过任意手段施法的媒质消耗按配置折扣。
 */
@Mixin(CastingEnvironment.class)
public abstract class MixinCastingEnvironment {
    @Inject(method = "precheckAction", at = @At("HEAD"))
    private void hexspoon$voidLock(PatternShapeMatch match, CallbackInfo ci) throws Exception {
        var caster = ((CastingEnvironment) (Object) this).getCastingEntity();
        if (caster instanceof ServerPlayer player) {
            if (InfinityVoidField.INSTANCE.isLocked(player)) {
                throw new MishapDisallowedSpell("void_locked", null);
            }
            if (HexSpoonConfig.server().sanity().getEnabled() && SanityManager.isLockActive(player)) {
                throw new MishapDisallowedSpell("sanity_broken", null);
            }
        }
    }

    @ModifyVariable(method = "extractMedia", at = @At("HEAD"), argsOnly = true, index = 1)
    private long hexspoon$fracturedDiscount(long cost) {
        if (cost <= 0L) {
            return cost;
        }
        var caster = ((CastingEnvironment) (Object) this).getCastingEntity();
        if (caster instanceof ServerPlayer player) {
            var cfg = HexSpoonConfig.server().sanity();
            if (cfg != null && cfg.getEnabled()) {
                double multiplier = 1.0;
                if (cfg.getEnableFracturedDiscount() && SanityManager.isFracturedDiscountActive(player)) {
                    double frac = cfg.getFracturedMediaCostMultiplier();
                    if (SanityTruthVerse.hasVerse(player, 3)) {
                        frac *= 0.8;
                    }
                    multiplier *= frac;
                }
                if (CurseStrikeManager.isFlowActive(player)) {
                    multiplier *= cfg.getFlowMediaCostMultiplier();
                }
                if (multiplier < 0.9999) {
                    return Math.max(1L, Math.round(cost * multiplier));
                }
            }
        }
        return cost;
    }

    /** 燃思：extractMedia 返回剩余未付清媒质时，用理智按比例抵扣（simulate 模式只试算不扣理智）。 */
    @Inject(method = "extractMedia", at = @At("RETURN"), cancellable = true)
    private void hexspoon$burnSanityMedia(long cost, boolean simulate, CallbackInfoReturnable<Long> cir) {
        long remaining = cir.getReturnValue();
        if (remaining <= 0L) {
            return;
        }
        var caster = ((CastingEnvironment) (Object) this).getCastingEntity();
        if (caster instanceof ServerPlayer player) {
            long after = SanityManager.payWithBurningSanity(player, remaining, simulate);
            if (after != remaining) {
                cir.setReturnValue(after);
            }
        }
    }
}
