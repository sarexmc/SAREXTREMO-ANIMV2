package com.sarexstudio.anim.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La capa se mueve con el torso animado. */
@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin
        extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final String RENDER = "render(Lnet/minecraft/client/util/math/MatrixStack;"
            + "Lnet/minecraft/client/render/VertexConsumerProvider;I"
            + "Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFFFFF)V";

    private CapeFeatureRendererMixin(FeatureRendererContext<AbstractClientPlayerEntity,
            PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Inject(method = RENDER, at = @At("HEAD"))
    private void sarexanim$follow(MatrixStack matrices, VertexConsumerProvider consumers, int light,
            AbstractClientPlayerEntity e, float a, float b, float c, float d, float f, float g, CallbackInfo ci) {
        ModelPart body = getContextModel().body;
        matrices.push();
        matrices.translate(body.pivotX / 16f, body.pivotY / 16f, body.pivotZ / 16f);
        // Minecraft ya inclina la capa 25 grados al agacharse: se descuentan.
        float extra = e.isInSneakingPose() ? (float) Math.toRadians(25) : 0;
        matrices.multiply(new Quaternionf().rotationZYX(body.roll, body.yaw, body.pitch - extra));
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void sarexanim$restore(MatrixStack matrices, VertexConsumerProvider consumers, int light,
            AbstractClientPlayerEntity e, float a, float b, float c, float d, float f, float g, CallbackInfo ci) {
        matrices.pop();
    }
}
