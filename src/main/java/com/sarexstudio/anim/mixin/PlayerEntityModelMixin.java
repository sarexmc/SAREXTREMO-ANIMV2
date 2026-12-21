package com.sarexstudio.anim.mixin;

import com.sarexstudio.anim.Animator;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin<T extends LivingEntity> extends BipedEntityModel<T> {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;
    @Shadow @Final public ModelPart jacket;
    @Shadow @Final private ModelPart cloak;

    private PlayerEntityModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void sarexanim$animate(T e, float limbAngle, float limbSpeed, float age, float headYaw, float headPitch, CallbackInfo ci) {
        // Todo en cero = brazo en primera persona: no tocar.
        if (!(e instanceof AbstractClientPlayerEntity) || (age == 0 && limbAngle == 0 && limbSpeed == 0)) return;
        Animator.apply(e, limbSpeed, age, handSwingProgress, headYaw, headPitch, body, head, rightArm, leftArm, rightLeg, leftLeg);
        // La capa la coloca CapeFeatureRendererMixin: se quita el ajuste de agachado de Minecraft.
        boolean bare = e.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isEmpty();
        cloak.pivotY = bare ? 0 : -0.85f;
        cloak.pivotZ = bare ? 0 : -1.1f;
        hat.copyTransform(head);
        jacket.copyTransform(body);
        rightSleeve.copyTransform(rightArm);
        leftSleeve.copyTransform(leftArm);
        rightPants.copyTransform(rightLeg);
        leftPants.copyTransform(leftLeg);
    }
}
