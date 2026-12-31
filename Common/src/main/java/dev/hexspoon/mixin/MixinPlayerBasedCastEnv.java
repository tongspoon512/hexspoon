package dev.hexspoon.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv;
import at.petrak.hexcasting.common.casting.actions.spells.domain.AreaField;
import dev.hexspoon.HexSpoon;
import dev.hexspoon.sanity.SanityCastingExtension;
import dev.hexspoon.sanity.SanityManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把 HexSpoon 的施法环境扩展挂到 HexCasting 的 {@link PlayerBasedCastEnv} 上：
 * <ul>
 *   <li>玩家自己释放的领域会被视作额外施法范围；</li>
 *   <li>已启迪的玩家只要带着缓释锯，就不允许再以消耗生命值的方式施法；</li>
 *   <li>挂载理智系统施法后置扩展（事故扣理智）并统计过载扣血对应的理智损耗。</li>
 * </ul>
 */
@Mixin(PlayerBasedCastEnv.class)
public abstract class MixinPlayerBasedCastEnv {
    @Shadow
    @Final
    protected ServerPlayer caster;

    @Unique
    private float hexspoon$sanityHealthBefore;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void hexspoon$attachSanityExtension(ServerPlayer caster, InteractionHand hand, CallbackInfo ci) {
        CastingEnvironment self = (CastingEnvironment) (Object) this;
        if (self.getExtension(SanityCastingExtension.KEY) == null) {
            self.addExtension(new SanityCastingExtension(caster));
        }
    }

    @Inject(method = "extractMediaFromInventory", at = @At("HEAD"))
    private void hexspoon$sanityOvercastHead(long costLeft, boolean allowOvercast, boolean simulate,
                                             CallbackInfoReturnable<Long> cir) {
        if (!simulate) {
            this.hexspoon$sanityHealthBefore = this.caster.getHealth();
        }
    }

    @Inject(method = "extractMediaFromInventory", at = @At("RETURN"))
    private void hexspoon$sanityOvercastReturn(long costLeft, boolean allowOvercast, boolean simulate,
                                               CallbackInfoReturnable<Long> cir) {
        if (!simulate) {
            float lost = this.hexspoon$sanityHealthBefore - this.caster.getHealth();
            if (lost > 0.001f) {
                SanityManager.onOvercastHealthLost(this.caster, lost);
            }
        }
    }

    @Inject(method = "isVecInRangeEnvironment", at = @At("RETURN"), cancellable = true)
    private void hexspoon$domainExtendsRange(Vec3 vec, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) {
            return;
        }
        if (this.caster.level() instanceof ServerLevel serverLevel
            && AreaField.INSTANCE.findOwnedContaining(serverLevel, this.caster.getUUID(), vec) != null) {
            cir.setReturnValue(true);
        }
    }

    // 目标方法签名为 (long costLeft, boolean allowOvercast, boolean simulate)；
    // 实例方法 this 占槽位 0，long 占 1-2，allowOvercast 位于槽位 3。
    @ModifyVariable(method = "extractMediaFromInventory", at = @At("HEAD"), index = 3, argsOnly = true)
    private boolean hexspoon$sawBlocksOvercast(boolean allowOvercast) {
        // isEnlightened 声明在父类 CastingEnvironment 上，Mixin 无法 @Shadow 继承方法，故直接转型调用
        if (!allowOvercast || !((CastingEnvironment) (Object) this).isEnlightened()) {
            return allowOvercast;
        }
        var sawId = HexSpoon.id("slow_release_saw");
        for (ItemStack stack : this.caster.getInventory().getNonEquipmentItems()) {
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(sawId)) {
                return false;
            }
        }
        return allowOvercast;
    }
}
