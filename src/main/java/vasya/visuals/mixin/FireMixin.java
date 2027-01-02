package vasya.visuals.mixin;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vasya.visuals.ViewModel;

@Mixin(ScreenEffectRenderer.class)
abstract class FireMixin {
    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
    private static void vasya$noFire(CallbackInfo ci) {
        if (ViewModel.hideFire()) ci.cancel();
    }
}
