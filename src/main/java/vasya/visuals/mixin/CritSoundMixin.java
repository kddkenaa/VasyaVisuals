package vasya.visuals.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vasya.visuals.ViewModel;

@Mixin(ClientPacketListener.class)
abstract class CritSoundMixin {
    @Inject(method = "handleSoundEvent", at = @At("HEAD"), cancellable = true, require = 0)
    private void vasya$muteCrit(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (ViewModel.muteSound(packet.getSound().value(), packet.getX(), packet.getY(), packet.getZ())) ci.cancel();
    }
}
