package vasya.visuals.mixin;

import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vasya.visuals.ViewModel;

@Mixin(HumanoidMobRenderer.class)
abstract class ArmorMixin {
    // только картинка: предмет остаётся надетым и защищает как обычно
    @Inject(method = "getEquipmentIfRenderable", at = @At("HEAD"), cancellable = true)
    private static void vasya$hideOwnArmor(LivingEntity entity, EquipmentSlot slot,
                                           CallbackInfoReturnable<ItemStack> cir) {
        if (ViewModel.hideArmor(entity, slot)) cir.setReturnValue(ItemStack.EMPTY);
    }
}
