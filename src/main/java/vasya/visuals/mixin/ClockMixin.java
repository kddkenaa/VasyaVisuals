package vasya.visuals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vasya.visuals.World;

@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
abstract class ClockMixin {
    @Inject(method = "totalTicks", at = @At("HEAD"), cancellable = true, require = 0)
    private void vasya$time(CallbackInfoReturnable<Long> callback) {
        if (World.timeActive()) callback.setReturnValue(World.timeTicks());
    }

    @Inject(method = "partialTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void vasya$partial(CallbackInfoReturnable<Float> callback) {
        if (World.timeActive()) callback.setReturnValue(0f);
    }
}
