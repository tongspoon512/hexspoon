package pub.pigeon.yggdyy.hexcreating.mixin;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.ParticleSpray;
import at.petrak.hexcasting.api.casting.RenderedSpell;
import at.petrak.hexcasting.api.casting.castables.SpellAction;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.mishaps.MishapAlreadyBrainswept;
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBrainsweep;
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.mod.HexTags;
import at.petrak.hexcasting.common.casting.actions.spells.great.OpBrainsweep;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pub.pigeon.yggdyy.hexcreating.boss.HexCreatingBoss;
import pub.pigeon.yggdyy.hexcreating.boss.ItemAnomalousThoughtKey;

import java.util.List;

/**
 * 对坚守者在幽匿催发体上施放剥离意识时，改为掉落「思维之匙」而不是执行原版配方。
 */
@Mixin(OpBrainsweep.class)
public abstract class OpBrainsweepBossMixin {
    private static final int PARTICLE_COLOR = 0xB56BFF;

    @Inject(
        method = "execute(Ljava/util/List;Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)Lat/petrak/hexcasting/api/casting/castables/SpellAction$Result;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void hexcreating$brainsweepBoss(List<? extends Iota> args, CastingEnvironment env,
                                            CallbackInfoReturnable<SpellAction.Result> cir) {
        if (!HexCreatingBoss.isEnabled()) {
            return;
        }
        Mob sacrifice = OperatorUtils.getMob(args, 0, 2);
        Vec3 vec = OperatorUtils.getVec3(args, 1, 2);
        if (!(sacrifice instanceof Warden)) {
            return;
        }
        BlockPos pos = BlockPos.containing(vec);
        if (env.getWorld().getBlockState(pos).getBlock() != Blocks.SCULK_CATALYST) {
            return;
        }
        // 与原版剥离意识相同的校验顺序
        env.assertVecInRange(vec);
        env.assertEntityInRange(sacrifice);
        if (!env.canEditBlockAt(pos)) {
            throw new MishapBadLocation(vec, "forbidden");
        }
        if (sacrifice.getType().builtInRegistryHolder().is(HexTags.Entities.NO_BRAINSWEEPING)) {
            throw new MishapBadBrainsweep(sacrifice, pos);
        }
        if (IXplatAbstractions.INSTANCE.isBrainswept(sacrifice)) {
            throw new MishapAlreadyBrainswept(sacrifice);
        }
        cir.setReturnValue(new SpellAction.Result(
            new BossBrainsweepSpell(sacrifice, pos),
            20L * MediaConstants.DUST_UNIT,
            List.of(
                ParticleSpray.cloud(sacrifice.position(), 1.0, 20),
                ParticleSpray.burst(Vec3.atCenterOf(pos), 0.3, 100)
            ),
            1L
        ));
    }

    private static final class BossBrainsweepSpell implements RenderedSpell {
        private final Mob sacrifice;
        private final BlockPos pos;

        private BossBrainsweepSpell(Mob sacrifice, BlockPos pos) {
            this.sacrifice = sacrifice;
            this.pos = pos;
        }

        @Override
        public void cast(CastingEnvironment env) {
            ServerLevel level = env.getWorld();
            level.setBlockAndUpdate(pos, Blocks.SCULK.defaultBlockState());
            HexAPI.instance().brainsweep(sacrifice);
            level.playSound(null, pos, SoundEvents.WARDEN_DEATH, SoundSource.PLAYERS, 1.0f, 0.8f);
            level.playSound(null, pos, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1.0f, 1.0f);
            level.sendParticles(ParticleTypes.SCULK_SOUL,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.05);
            level.sendParticles(new DustParticleOptions(PARTICLE_COLOR, 1.4f),
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 30, 0.5, 0.7, 0.5, 0.05);
            sacrifice.discard();
            ItemStack key = ItemAnomalousThoughtKey.createKeyStack(level);
            if (env.getCastingEntity() instanceof ServerPlayer player) {
                if (!player.getInventory().add(key)) {
                    Block.popResource(level, player.blockPosition(), key);
                }
            } else {
                Block.popResource(level, pos.above(), key);
            }
        }
    }
}
