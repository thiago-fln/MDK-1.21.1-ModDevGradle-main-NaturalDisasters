package com.naturaldisasters.entity;

import com.naturaldisasters.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Fire whirl: born when a tornado crosses lava or a large fire. Ignites everything it touches and spreads fire.
 * It keeps the shape of the tornado it came from ({@link #getBaseShape()}): a wedge becomes a wedge of fire, a
 * multivortex keeps its burning sub-vortices, and so on.
 */
public class FirenadoEntity extends MultivortexEntity {
    private static final EntityDataAccessor<Integer> DATA_BASE = SynchedEntityData.defineId(FirenadoEntity.class, EntityDataSerializers.INT);

    /** Types a firenado can take the shape of. */
    public static final List<TornadoVariant> SHAPES = List.of(TornadoVariant.CLASSIC, TornadoVariant.WEDGE, TornadoVariant.ROPE,
            TornadoVariant.LANDSPOUT, TornadoVariant.MULTIVORTEX, TornadoVariant.EL_RENO);

    public FirenadoEntity(EntityType<? extends TornadoEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BASE, TornadoVariant.CLASSIC.ordinal());
    }

    public TornadoVariant getBaseShape() {
        TornadoVariant v = TornadoVariant.byId(entityData.get(DATA_BASE));
        return SHAPES.contains(v) ? v : TornadoVariant.CLASSIC;
    }

    /** Sets which tornado type this firenado looks and behaves like, re-rolling its sub-vortices. */
    public void setBaseShape(TornadoVariant shape, RandomSource random) {
        entityData.set(DATA_BASE, (SHAPES.contains(shape) ? shape : TornadoVariant.CLASSIC).ordinal());
        setIntensity(getIntensity()); // re-apply the shape's limits
        onCreated(random);
    }

    @Override
    public TornadoShapes.Shape shape() {
        return TornadoShapes.of(getBaseShape());
    }

    @Override
    public void setIntensity(float intensity) {
        if (getBaseShape() == TornadoVariant.LANDSPOUT) intensity = Math.min(intensity, 1.9f);
        if (getBaseShape() == TornadoVariant.EL_RENO) intensity = Math.max(intensity, 3f);
        super.setIntensity(intensity);
    }

    @Override
    protected int minSubVortices() {
        return switch (getBaseShape()) {
            case MULTIVORTEX -> 2;
            case EL_RENO -> 4;
            default -> 0;
        };
    }

    @Override
    protected int maxSubVortices() {
        return switch (getBaseShape()) {
            case MULTIVORTEX -> 4;
            case EL_RENO -> 6;
            default -> 0;
        };
    }

    @Override
    public TornadoVariant getVariant() {
        return TornadoVariant.FIRENADO;
    }

    @Override
    protected boolean canBecomeFirenado() {
        return false;
    }

    @Override
    protected void onEntityInVortex(ServerLevel level, Entity e, double distance, float core) {
        super.onEntityInVortex(level, e, distance, core);
        if (distance < core * 1.3) {
            e.igniteForSeconds(6f);
            if (e instanceof LivingEntity && life % 20 == 0) e.hurt(level.damageSources().inFire(), 1f);
        }
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag) {
        entityData.set(DATA_BASE, TornadoVariant.byName(tag.getStringOr("BaseShape", "")).ordinal());
        super.readAdditionalSaveData(tag);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("BaseShape", getBaseShape().id());
    }

    @Override
    protected void variantTick(ServerLevel level) {
        if (!Config.FIRENADO_FIRE.get() || life % 4 != 0 || getScale() < 0.3f || !canDestroyBlocks(level)) return;
        float radius = getCoreRadius() * 1.4f;
        for (int i = 0; i < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2, rr = Math.sqrt(random.nextDouble()) * radius;
            int x = Mth.floor(getX() + Math.cos(a) * rr), z = Mth.floor(getZ() + Math.sin(a) * rr);
            BlockPos col = new BlockPos(x, (int) getY(), z);
            if (!level.isLoaded(col)) continue;
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            if (level.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
                level.setBlock(pos, BaseFireBlock.getState(level, pos), 11);
            }
        }
    }
}
