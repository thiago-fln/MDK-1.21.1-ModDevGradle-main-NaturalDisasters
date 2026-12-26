package com.naturaldisasters.mixin;

import com.naturaldisasters.client.ClientGameEvents;
import com.naturaldisasters.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sand, hurricane and flood-water fog (distance and colour). */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void naturaldisasters$fog(Camera camera, int renderDistance, DeltaTracker deltaTracker, float darken, ClientLevel level,
                                      CallbackInfoReturnable<FogData> cir) {
        FogData fog = cir.getReturnValue();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        ViewportEvent.ComputeFogColor color = new ViewportEvent.ComputeFogColor(camera, partial, fog.color.x(), fog.color.y(), fog.color.z());
        ClientGameEvents.onFogColor(color);
        fog.color.set(color.getRed(), color.getGreen(), color.getBlue(), fog.color.w());
        ViewportEvent.RenderFog distance = new ViewportEvent.RenderFog(camera, partial, fog.environmentalStart, fog.environmentalEnd);
        ClientGameEvents.onRenderFog(distance);
        fog.environmentalStart = distance.getNearPlaneDistance();
        fog.environmentalEnd = distance.getFarPlaneDistance();
    }
}
