package com.naturaldisasters.block;

import com.naturaldisasters.Config;
import com.naturaldisasters.client.ClientHooks;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SirenBlockEntity extends BlockEntity {
    /** Degrees per tick the horn turns while wailing (one sweep every 6 seconds). */
    public static final float HORN_SPEED = 3f;

    /** Client-side looping sound handle (kept as Object so this class stays server-safe). */
    public Object clientSound;
    /** Client-side horn yaw in degrees (0 = east, 90 = south); NaN until first ticked. */
    public float hornAngle = Float.NaN, hornAnglePrev;

    public SirenBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SIREN_BE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SirenBlockEntity siren) {
        if (level.isClientSide) {
            siren.tickHorn(state);
            ClientHooks.tickSiren(siren, state);
            return;
        }
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), 20) != 0) return;
        boolean active = WeatherEngine.isTornadoThreat((ServerLevel) level, pos,
                Config.SIREN_RADIUS.get(), Config.SIREN_MIN_CATEGORY.get());
        if (active != state.getValue(SirenBlock.ACTIVE)) {
            level.setBlock(pos, state.setValue(SirenBlock.ACTIVE, active), 3);
        }
    }

    private void tickHorn(BlockState state) {
        if (Float.isNaN(hornAngle)) hornAngle = facingAngle(state);
        hornAnglePrev = hornAngle;
        if (state.getValue(SirenBlock.ACTIVE)) {
            hornAngle += HORN_SPEED;
            if (hornAngle >= 360f) {
                hornAngle -= 360f;
                hornAnglePrev -= 360f;
            }
        }
    }

    /** Horn yaw while idle: where the siren was placed facing. */
    public static float facingAngle(BlockState state) {
        return switch (state.getValue(SirenBlock.FACING)) {
            case EAST -> 0f;
            case SOUTH -> 90f;
            case WEST -> 180f;
            default -> 270f;
        };
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(getBlockPos()).inflate(1.5);
    }
}
