package me.fennec.ustadh.mixin;

import me.fennec.ustadh.Watcher;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "onCraftedBy", at = @At("HEAD"))
    private void ustadh$crafted(Level level, Player player, int amount, CallbackInfo ci) {
        if (level.isClientSide) Watcher.item("craft", (ItemStack) (Object) this);
    }
}
