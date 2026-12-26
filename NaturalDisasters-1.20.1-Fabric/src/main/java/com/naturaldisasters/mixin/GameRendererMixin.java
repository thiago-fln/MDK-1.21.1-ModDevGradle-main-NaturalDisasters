package com.naturaldisasters.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naturaldisasters.client.ClientGameEvents;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Camera roll of the shake, folded into the projection like the vanilla view bobbing. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), index = 0)
    private PoseStack naturaldisasters$roll(PoseStack poseStack) {
        if (ClientGameEvents.cameraRoll != 0f) poseStack.mulPose(Axis.ZP.rotationDegrees(ClientGameEvents.cameraRoll));
        return poseStack;
    }
}
