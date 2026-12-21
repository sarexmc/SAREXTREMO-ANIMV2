package com.sarexstudio.anim.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Todos los jugadores usan el modelo slim (brazos de 3 pixeles). */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class SlimSkinMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void sarexanim$slim(CallbackInfoReturnable<SkinTextures> cir) {
        SkinTextures t = cir.getReturnValue();
        if (t.model() != SkinTextures.Model.SLIM) {
            cir.setReturnValue(new SkinTextures(t.texture(), t.textureUrl(), t.capeTexture(),
                    t.elytraTexture(), SkinTextures.Model.SLIM, t.secure()));
        }
    }
}
