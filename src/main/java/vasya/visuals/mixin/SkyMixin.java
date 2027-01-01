package vasya.visuals.mixin;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vasya.visuals.World;

@Mixin(SkyRenderer.class)
abstract class SkyMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void vasya$sky(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
        if (!World.skyActive() || state.skyColor == null) return;
        int c = World.skyColor();
        state.skyColor = new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f);
    }
}
