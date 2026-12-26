package com.naturaldisasters.mixin;

import com.naturaldisasters.client.ClientGameEvents;
import com.naturaldisasters.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Earthquake / tornado camera shake (pitch and yaw; the roll is applied in GameRendererMixin). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Inject(method = "setup", at = @At("TAIL"))
    private void naturaldisasters$shake(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick,
                                        CallbackInfo ci) {
        ViewportEvent.ComputeCameraAngles event = new ViewportEvent.ComputeCameraAngles((Camera) (Object) this, partialTick,
                getYRot(), getXRot(), 0f);
        ClientGameEvents.onCameraAngles(event);
        ClientGameEvents.cameraRoll = event.getRoll();
        if (event.getYaw() != getYRot() || event.getPitch() != getXRot()) setRotation(event.getYaw(), event.getPitch());
    }
}
