package vasya.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vasya.visuals.ChunkAnim;

@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$Configs")
abstract class ChunkShaderMixin {
    @ModifyReturnValue(method = "getShader", at = @At("RETURN"), require = 0)
    private String vasya$chunks(String source, @Local(argsOnly = true) Identifier location) {
        return location.getPath().contains("block_layer_opaque") ? ChunkAnim.inject(source) : source;
    }
}
