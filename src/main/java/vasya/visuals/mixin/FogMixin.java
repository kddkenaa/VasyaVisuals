package vasya.visuals.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vasya.visuals.World;

@Mixin(FogRenderer.class)
abstract class FogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"), require = 0)
    private void vasya$fog(Camera camera, int chunks, DeltaTracker delta, float darkness,
                           ClientLevel level, CallbackInfoReturnable<FogData> callback) {
        FogData fog = callback.getReturnValue();
        // даль красится в цвет неба, дальность не меняется
        if (fog == null || !World.fogActive() || fog.environmentalEnd < 100) return;
        int c = World.fogColor();
        fog.color.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, fog.color.w);
    }
}
