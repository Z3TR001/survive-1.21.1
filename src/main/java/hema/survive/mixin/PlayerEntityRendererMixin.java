package hema.survive.mixin;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import hema.survive.BodyData;
import hema.survive.ProstheticFeatureRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {

    @Inject(method = "setModelPose", at = @At("TAIL"), require = 0)
    private void survive$hideLimbs(AbstractClientPlayerEntity player, CallbackInfo ci) {
        BodyData d = BodyState.view(player);
        PlayerEntityModel<AbstractClientPlayerEntity> m = ((PlayerEntityRenderer) (Object) this).getModel();
        if (d.gone(BodyPart.RIGHT_ARM) || d.prosthetic(BodyPart.RIGHT_ARM)) {
            m.rightArm.visible = false;
            m.rightSleeve.visible = false;
        }
        if (d.gone(BodyPart.LEFT_ARM) || d.prosthetic(BodyPart.LEFT_ARM)) {
            m.leftArm.visible = false;
            m.leftSleeve.visible = false;
        }
        if (d.gone(BodyPart.RIGHT_LEG) || d.prosthetic(BodyPart.RIGHT_LEG)) {
            m.rightLeg.visible = false;
            m.rightPants.visible = false;
        }
        if (d.gone(BodyPart.LEFT_LEG) || d.prosthetic(BodyPart.LEFT_LEG)) {
            m.leftLeg.visible = false;
            m.leftPants.visible = false;
        }
    }

    @Inject(method = "renderRightArm", at = @At("HEAD"), cancellable = true, require = 0)
    private void survive$rightArm(MatrixStack matrices, VertexConsumerProvider vcp, int light,
                                  AbstractClientPlayerEntity player, CallbackInfo ci) {
        BodyData d = BodyState.view(player);
        if (d.gone(BodyPart.RIGHT_ARM)) {
            ci.cancel();
        } else if (d.prosthetic(BodyPart.RIGHT_ARM)
                && ProstheticFeatureRenderer.renderFirstPerson((PlayerEntityRenderer) (Object) this, matrices, vcp, light, player, true)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLeftArm", at = @At("HEAD"), cancellable = true, require = 0)
    private void survive$leftArm(MatrixStack matrices, VertexConsumerProvider vcp, int light,
                                 AbstractClientPlayerEntity player, CallbackInfo ci) {
        BodyData d = BodyState.view(player);
        if (d.gone(BodyPart.LEFT_ARM)) {
            ci.cancel();
        } else if (d.prosthetic(BodyPart.LEFT_ARM)
                && ProstheticFeatureRenderer.renderFirstPerson((PlayerEntityRenderer) (Object) this, matrices, vcp, light, player, false)) {
            ci.cancel();
        }
    }
}
