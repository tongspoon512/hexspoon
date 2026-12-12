package dev.hexspoon.neoforge.mixin;

import at.petrak.hexcasting.api.addldata.ADIotaHolder;
import at.petrak.hexcasting.neoforge.addldata.NeoStaticIotaHolder;
import at.petrak.hexcasting.neoforge.xplat.NeoForgeXplatImpl;
import dev.hexspoon.api.BookPages;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MoreIotas：让成书/书与笔也能作为 iota 数据源（读取为字符串列表）。
 */
@Mixin(NeoForgeXplatImpl.class)
public abstract class MixinNeoForgeXplatImpl {
    @Inject(method = "findDataHolder(Lnet/minecraft/world/item/ItemStack;)Lat/petrak/hexcasting/api/addldata/ADIotaHolder;",
        at = @At("HEAD"), cancellable = true)
    private void hexspoon$bookPages(ItemStack stack, CallbackInfoReturnable<ADIotaHolder> cir) {
        if (BookPages.of(stack) != null) {
            cir.setReturnValue(new NeoStaticIotaHolder(stack, BookPages::of));
        }
    }
}
