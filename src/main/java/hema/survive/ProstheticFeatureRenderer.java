package hema.survive;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.*;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class ProstheticFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {

    public static final EntityModelLayer LAYER = new EntityModelLayer(Survive.id("prosthetic"), "main");
    private static final Identifier TEXTURE = Survive.id("textures/entity/prosthetic.png");
    private static ModelPart rightArm, leftArm, rightLeg, leftLeg;

    public ProstheticFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context, ModelPart root) {
        super(context);
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }


    public static TexturedModelData createModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("right_arm", arm(-1.0f), ModelTransform.NONE);
        root.addChild("left_arm", arm(1.0f), ModelTransform.NONE);
        root.addChild("right_leg", leg(), ModelTransform.NONE);
        root.addChild("left_leg", leg(), ModelTransform.NONE);
        return TexturedModelData.of(data, 64, 64);
    }

    private static ModelPartBuilder arm(float cx) {
        return ModelPartBuilder.create()
                .uv(0, 0).cuboid(cx - 2.5f, -2.5f, -2.5f, 5, 3, 5)
                .uv(0, 10).cuboid(cx - 1.5f, 0.5f, -1.5f, 3, 6, 3)
                .uv(20, 10).cuboid(cx - 2.0f, 6.5f, -2.0f, 4, 1, 4)
                .uv(0, 22).cuboid(cx - 2.0f, 7.5f, -1.5f, 4, 3, 3)
                .uv(16, 22).cuboid(cx - 2.0f, 10.5f, -1.5f, 1, 2, 3)
                .uv(16, 22).cuboid(cx - 0.5f, 10.5f, -1.5f, 1, 2, 3)
                .uv(16, 22).cuboid(cx + 1.0f, 10.5f, -1.5f, 1, 2, 3);
    }

    private static ModelPartBuilder leg() {
        return ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.5f, -0.5f, -2.5f, 5, 3,5)
                .uv(24, 0).cuboid(-2.5f, 2.5f, -2.5f, 5,1, 5)
                .uv(0, 32).cuboid(-1.0f, 3.5f, -1.0f, 2, 7, 2)
                .uv(12, 32).cuboid(-2.0f, 10.0f, -2.5f, 4, 2, 5);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        if (player.isInvisible())
            return;
        BodyData d = BodyState.view(player);
        if (d.prostheticMask == 0)
            return;

        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        int overlay = LivingEntityRenderer.getOverlay(player, 0.0f);
        PlayerEntityModel<AbstractClientPlayerEntity> m = getContextModel();

        draw(d, BodyPart.RIGHT_ARM, m.rightArm, rightArm, matrices, vc, light, overlay);
        draw(d, BodyPart.LEFT_ARM, m.leftArm, leftArm, matrices, vc, light, overlay);
        draw(d, BodyPart.RIGHT_LEG, m.rightLeg, rightLeg, matrices, vc, light, overlay);
        draw(d, BodyPart.LEFT_LEG, m.leftLeg, leftLeg, matrices, vc, light, overlay);
    }

    private static void draw(BodyData d, BodyPart part, ModelPart anchor, ModelPart custom,
                             MatrixStack matrices, VertexConsumer vc, int light, int overlay) {

        if (custom == null || !d.prosthetic(part) || d.gone(part))
            return;
        matrices.push();
        anchor.rotate(matrices);
        custom.render(matrices, vc, light, overlay);
        matrices.pop();
    }

    public static boolean renderFirstPerson(PlayerEntityRenderer renderer, MatrixStack matrices,
                                            VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player, boolean right) {
        ModelPart custom = right ? rightArm : leftArm;
        if (custom == null)
            return false;

        PlayerEntityModel<AbstractClientPlayerEntity> m = renderer.getModel();
        m.handSwingProgress = 0.0f;
        m.sneaking = false;
        m.leaningPitch   = 0.0f;
        m.setAngles(player, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);

        ModelPart anchor = right ? m.rightArm : m.leftArm;
        anchor.pitch = 0.0f;

        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        matrices.push();
        anchor.rotate(matrices);
        custom.render(matrices, vc, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        return true;
    }
}