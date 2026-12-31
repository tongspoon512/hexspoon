package dev.hexspoon.sanity;

import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 挂在 {@code PlayerBasedCastEnv} 上的施法后置扩展：捕获手持/封装物品施法产生的
 * {@code DoMishap} 副作用并交由理智系统按令牌桶扣除理智。
 * <p>
 * 磁带（PackagedItemCastEnv 之外）、法环（CircleCastEnv）与领域环境并非 PlayerBasedCastEnv，
 * 天然不会挂载本扩展，避免自动化装置触发事故时误伤玩家理智。
 */
public final class SanityCastingExtension implements CastingEnvironmentComponent.PostExecution {
    public static final CastingEnvironmentComponent.Key<SanityCastingExtension> KEY =
        new CastingEnvironmentComponent.Key<>() {};

    private final ServerPlayer caster;

    public SanityCastingExtension(ServerPlayer caster) {
        this.caster = caster;
    }

    @Override
    public CastingEnvironmentComponent.Key<?> getKey() {
        return KEY;
    }

    @Override
    public void onPostExecution(CastResult result) {
        List<Mishap> mishaps = null;
        for (OperatorSideEffect effect : result.getSideEffects()) {
            if (effect instanceof OperatorSideEffect.DoMishap doMishap) {
                if (mishaps == null) {
                    mishaps = new ArrayList<>();
                }
                mishaps.add(doMishap.getMishap());
            }
        }
        if (mishaps != null) {
            SanityManager.onMishapsObserved(this.caster, mishaps);
        }
    }
}
