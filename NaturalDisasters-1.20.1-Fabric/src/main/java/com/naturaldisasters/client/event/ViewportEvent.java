package com.naturaldisasters.client.event;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Camera;

/** Camera and fog hooks filled in by the mod's mixins (mirrors NeoForge's ViewportEvent). */
public abstract class ViewportEvent {
    private final Camera camera;
    private final double partialTick;

    protected ViewportEvent(Camera camera, double partialTick) {
        this.camera = camera;
        this.partialTick = partialTick;
    }

    public Camera getCamera() {
        return camera;
    }

    public double getPartialTick() {
        return partialTick;
    }

    public static final class ComputeCameraAngles extends ViewportEvent {
        private float yaw, pitch, roll;

        public ComputeCameraAngles(Camera camera, double partialTick, float yaw, float pitch, float roll) {
            super(camera, partialTick);
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
        }

        public float getYaw() { return yaw; }
        public void setYaw(float yaw) { this.yaw = yaw; }
        public float getPitch() { return pitch; }
        public void setPitch(float pitch) { this.pitch = pitch; }
        public float getRoll() { return roll; }
        public void setRoll(float roll) { this.roll = roll; }
    }

    public static final class RenderFog extends ViewportEvent {
        private float near, far;
        private FogShape shape;
        private boolean canceled;

        public RenderFog(Camera camera, double partialTick, float near, float far, FogShape shape) {
            super(camera, partialTick);
            this.near = near;
            this.far = far;
            this.shape = shape;
        }

        public float getNearPlaneDistance() { return near; }
        public void setNearPlaneDistance(float near) { this.near = near; }
        public float getFarPlaneDistance() { return far; }
        public void setFarPlaneDistance(float far) { this.far = far; }
        public FogShape getFogShape() { return shape; }
        public void setFogShape(FogShape shape) { this.shape = shape; }
        /** Apply the changed fog distances and shape. */
        public void setCanceled(boolean canceled) { this.canceled = canceled; }
        public boolean isCanceled() { return canceled; }
    }

    public static final class ComputeFogColor extends ViewportEvent {
        private float red, green, blue;

        public ComputeFogColor(Camera camera, double partialTick, float red, float green, float blue) {
            super(camera, partialTick);
            this.red = red;
            this.green = green;
            this.blue = blue;
        }

        public float getRed() { return red; }
        public void setRed(float red) { this.red = red; }
        public float getGreen() { return green; }
        public void setGreen(float green) { this.green = green; }
        public float getBlue() { return blue; }
        public void setBlue(float blue) { this.blue = blue; }
    }
}
