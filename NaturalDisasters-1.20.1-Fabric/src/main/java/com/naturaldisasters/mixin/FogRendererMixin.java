package com.naturaldisasters.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.naturaldisasters.client.ClientGameEvents;
import com.naturaldisasters.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sand, hurricane and flood-water fog. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Shadow
    private static float fogRed;
    @Shadow
    private static float fogGreen;
    @Shadow
    private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void naturaldisasters$fogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                                  float darken, CallbackInfo ci) {
        ViewportEvent.ComputeFogColor event = new ViewportEvent.ComputeFogColor(camera, partialTick, fogRed, fogGreen, fogBlue);
        ClientGameEvents.onFogColor(event);
        if (event.getRed() != fogRed || event.getGreen() != fogGreen || event.getBlue() != fogBlue) {
            fogRed = event.getRed();
            fogGreen = event.getGreen();
            fogBlue = event.getBlue();
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0f);
        }
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void naturaldisasters$fog(Camera camera, FogRenderer.FogMode mode, float farPlane, boolean thickFog,
                                             float partialTick, CallbackInfo ci) {
        ViewportEvent.RenderFog event = new ViewportEvent.RenderFog(camera, partialTick, RenderSystem.getShaderFogStart(),
                RenderSystem.getShaderFogEnd(), RenderSystem.getShaderFogShape());
        ClientGameEvents.onRenderFog(event);
        if (event.isCanceled()) {
            RenderSystem.setShaderFogStart(event.getNearPlaneDistance());
            RenderSystem.setShaderFogEnd(event.getFarPlaneDistance());
            RenderSystem.setShaderFogShape(event.getFogShape());
        }
    }
}
