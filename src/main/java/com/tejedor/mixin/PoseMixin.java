package com.tejedor.mixin;

import com.tejedor.Balanceo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PoseMixin<T extends LivingEntity> extends BipedEntityModel<T> {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;

    private PoseMixin(ModelPart root) { super(root); }

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void tejedor$pose(T entity, float a, float b, float age, float c, float d, CallbackInfo ci) {
        if (entity != MinecraftClient.getInstance().player) return;
        if (Balanceo.giro > 0) {                 // voltereta: cuerpo encogido
            tejedor$set(rightArm, -1.3f, 0, 0.2f);
            tejedor$set(leftArm, -1.3f, 0, -0.2f);
            tejedor$set(rightLeg, -1.7f, 0, 0.1f);
            tejedor$set(leftLeg, -1.7f, 0, -0.1f);
        } else if (Balanceo.colgado()) {
            boolean der = Balanceo.ancla[0] != null, izq = Balanceo.ancla[1] != null;
            float ola = (float) Math.sin(age * 0.15f) * 0.15f;
            float vy = (float) Math.max(-1, Math.min(1, entity.getVelocity().y));
            tejedor$set(rightArm, der ? -2.9f : 0.5f + ola, 0, der ? -0.15f : 1.1f);
            tejedor$set(leftArm, izq ? -2.9f : 0.5f + ola, 0, izq ? 0.15f : -1.1f);
            tejedor$set(rightLeg, der ? -1.0f - vy * 0.5f : 0.4f + ola, 0, 0);
            tejedor$set(leftLeg, der ? 0.4f + ola : -1.0f - vy * 0.5f, 0, 0);
        } else if (Balanceo.enAire) {            // planeo en caída
            tejedor$set(rightArm, 0.4f, 0, 1.4f);
            tejedor$set(leftArm, 0.4f, 0, -1.4f);
            tejedor$set(rightLeg, 0.3f, 0, 0.25f);
            tejedor$set(leftLeg, -0.6f, 0, -0.15f);
        } else return;
        rightSleeve.copyTransform(rightArm);
        leftSleeve.copyTransform(leftArm);
        rightPants.copyTransform(rightLeg);
        leftPants.copyTransform(leftLeg);
    }

    private void tejedor$set(ModelPart m, float x, float y, float z) {
        m.pitch = x; m.yaw = y; m.roll = z;
    }
}
