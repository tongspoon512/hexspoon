package dev.hexspoon.mixin;

import dev.hexspoon.curse.CurseStrikeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 咒力打击（黑闪）的物理伤害拦截与记录。
 *
 * <p>只关注玩家近战物理伤害（原版 is_player_attack 标签，覆盖剑/矛/重锤/空手）；
 * 在 hurtServer 入口拦截已登记待结算目标的伤害，并在返回时记录普通近战扣血。
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityHurt {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void hexspoon$curseStrikeHead(ServerLevel level, DamageSource source, float amount,
        CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (CurseStrikeManager.handleHurtHead(self, source, amount)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void hexspoon$curseStrikeReturn(ServerLevel level, DamageSource source, float amount,
        CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        CurseStrikeManager.handleHurtReturn(self, source, amount, cir.getReturnValue());
    }
}
