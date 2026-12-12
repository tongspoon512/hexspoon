package dev.hexspoon.mixin;

import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.mishaps.MishapDisallowedSpell;
import at.petrak.hexcasting.common.casting.actions.spells.domain.InfinityVoidField;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 无下限「领域展开」锁定期间，被锁定的玩家无法施放任何法术。
 */
@Mixin(CastingEnvironment.class)
public abstract class MixinCastingEnvironment {
    @Inject(method = "precheckAction", at = @At("HEAD"))
    private void hexspoon$voidLock(PatternShapeMatch match, CallbackInfo ci) throws Exception {
        var caster = ((CastingEnvironment) (Object) this).getCastingEntity();
        if (caster instanceof ServerPlayer player && InfinityVoidField.INSTANCE.isLocked(player)) {
            throw new MishapDisallowedSpell("void_locked", null);
        }
    }
}
