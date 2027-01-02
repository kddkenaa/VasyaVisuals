package vasya.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import vasya.visuals.ViewModel;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandMixin {
    @WrapMethod(method = "submitArmWithItem")
    private void vasya$viewModel(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state,
                                 float partialTick, float xRot, InteractionHand hand, float swing,
                                 ItemStack item, float equip, PoseStack pose, SubmitNodeCollector collector,
                                 int light, Operation<Void> original) {
        boolean main = hand == InteractionHand.MAIN_HAND;
        var avatar = player.avatarRenderState;
        boolean custom = avatar != null && ViewModel.active(main) && (!item.isEmpty() || ViewModel.emptyHand(main))
                && !(item.is(Items.SHIELD) && ViewModel.skipShield(main));
        boolean shield = avatar != null && item.is(Items.SHIELD) && ViewModel.smallShield();
        if (!custom && !shield) {
            original.call(player, state, partialTick, xRot, hand, swing, item, equip, pose, collector, light);
            return;
        }
        HumanoidArm arm = main ? avatar.mainArm : avatar.mainArm.getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.pushPose();
        if (custom) ViewModel.apply(pose, main, side, swing);
        if (shield) ViewModel.shield(pose, side);
        original.call(player, state, partialTick, xRot, hand, custom ? ViewModel.vanillaSwing(main, swing) : swing,
                item, custom ? ViewModel.equip(main, equip) : equip, pose, collector, light);
        pose.popPose();
    }
}
