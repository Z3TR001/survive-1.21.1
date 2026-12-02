package hema.survive.mixin;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import hema.survive.BodyData;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmorFeatureRendererMixin {

    @Inject(method = "renderArmor",
            at = @At(value = "INVOKE",
                    desc = @Desc(owner = ArmorFeatureRenderer.class, value = "setVisible",
                            args = {BipedEntityModel.class, EquipmentSlot.class}),
                    shift = At.Shift.AFTER))
    private void survive$hideLostLimbs(MatrixStack matrices, VertexConsumerProvider vcp, LivingEntity entity,
                                       EquipmentSlot slot, int light, BipedEntityModel<?> model, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player)) return;
        BodyData data = BodyState.view(player);
        if (data.gone(BodyPart.RIGHT_ARM)) model.rightArm.visible = false;
        if (data.gone(BodyPart.LEFT_ARM)) model.leftArm.visible = false;
        if (data.gone(BodyPart.RIGHT_LEG)) model.rightLeg.visible = false;
        if (data.gone(BodyPart.LEFT_LEG)) model.leftLeg.visible = false;
    }
}