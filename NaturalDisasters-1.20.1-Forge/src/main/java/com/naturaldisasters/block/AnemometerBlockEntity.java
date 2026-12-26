package com.naturaldisasters.block;

import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AnemometerBlockEntity extends BlockEntity {
    /** Client-side rotor yaw (degrees) and spin speed (degrees per tick), eased towards the measured wind. */
    public float rotor, rotorPrev, spin;

    public AnemometerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ANEMOMETER_BE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AnemometerBlockEntity be) {
        if (level.isClientSide) {
            // a light breeze still turns the cups; storms spin them into a blur
            float target = 2f + state.getValue(AnemometerBlock.WIND) * 4.5f;
            be.spin += (target - be.spin) * 0.05f;
            be.rotorPrev = be.rotor;
            be.rotor += be.spin;
            if (be.rotor >= 360f) {
                be.rotor -= 360f;
                be.rotorPrev -= 360f;
            }
            return;
        }
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), 20) != 0) return;
        int power = LocalWeather.windPower(LocalWeather.wind((ServerLevel) level, pos).kmh());
        if (power != state.getValue(AnemometerBlock.WIND)) {
            level.setBlock(pos, state.setValue(AnemometerBlock.WIND, power), 3);
        }
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return new net.minecraft.world.phys.AABB(getBlockPos()).inflate(0.5);
    }
}
