package com.tejedor.mixin;

import com.tejedor.Balanceo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class GiroMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V", at = @At("TAIL"))
    private void tejedor$giro(AbstractClientPlayerEntity p, MatrixStack m, float age, float yaw,
                              float delta, float scale, CallbackInfo ci) {
        if (p != MinecraftClient.getInstance().player) return;
        float grados = 0;
        if (Balanceo.giro > 0) grados = 360f * (1 - (Balanceo.giro - delta) / Balanceo.GIRO_TOTAL);
        else if (Balanceo.colgado()) grados = (float) Math.max(-35, Math.min(45, -p.getVelocity().y * 45));
        if (grados == 0) return;
        m.translate(0, 0.9, 0);
        m.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(grados));
        m.translate(0, -0.9, 0);
    }
}
