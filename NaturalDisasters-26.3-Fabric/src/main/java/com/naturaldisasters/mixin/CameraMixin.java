package com.naturaldisasters.mixin;

import com.naturaldisasters.client.ClientGameEvents;
import com.naturaldisasters.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Earthquake / tornado camera shake: yaw, pitch and roll after the camera follows its entity. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow @Final private static Vector3fc FORWARDS;
    @Shadow @Final private static Vector3fc UP;
    @Shadow @Final private static Vector3fc LEFT;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow @Final private Quaternionf rotation;
    @Shadow private int matrixPropertiesDirty;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void naturaldisasters$shake(float partialTicks, CallbackInfo ci) {
        ViewportEvent.ComputeCameraAngles event = new ViewportEvent.ComputeCameraAngles((Camera) (Object) this, partialTicks,
                yRot(), xRot(), 0f);
        ClientGameEvents.onCameraAngles(event);
        if (event.getYaw() == yRot() && event.getPitch() == xRot() && event.getRoll() == 0f) return;
        setRotation(event.getYaw(), event.getPitch());
        if (event.getRoll() != 0f) {
            float deg = (float) (Math.PI / 180.0);
            rotation.rotationYXZ((float) Math.PI - event.getYaw() * deg, -event.getPitch() * deg, -event.getRoll() * deg);
            FORWARDS.rotate(rotation, forwards);
            UP.rotate(rotation, up);
            LEFT.rotate(rotation, left);
            matrixPropertiesDirty |= 3;
        }
    }
}
