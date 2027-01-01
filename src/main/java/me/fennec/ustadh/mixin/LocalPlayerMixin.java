package me.fennec.ustadh.mixin;

import me.fennec.ustadh.Watcher;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"))
    private void ustadh$drop(boolean all, CallbackInfoReturnable<Boolean> cir) {
        Watcher.item("drop", ((LocalPlayer) (Object) this).getMainHandItem());
    }
}
