package com.naturaldisasters.block;

import com.mojang.serialization.MapCodec;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.weather.LocalWeather;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Cup anemometer: the cups spin with the local wind, right-click reads the speed and direction, and it gives a
 * redstone signal proportional to the wind (15 = 300 km/h, a violent tornado).
 */
public class AnemometerBlock extends BaseEntityBlock {
    public static final MapCodec<AnemometerBlock> CODEC = simpleCodec(AnemometerBlock::new);
    public static final IntegerProperty WIND = IntegerProperty.create("wind", 0, 15);
    private static final VoxelShape SHAPE = Shapes.or(box(4, 0, 4, 12, 1, 12), box(7, 1, 7, 9, 16, 9));

    public AnemometerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WIND, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WIND);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(WIND);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            LocalWeather.Wind w = LocalWeather.wind(server, pos);
            // the wind blows towards `angle`, so it comes from the opposite side
            Component from = Component.translatable(WeatherEngine.compassKey(0, 0, -Math.cos(w.angle()), -Math.sin(w.angle())));
            player.displayClientMessage(Component.translatable("message.naturaldisasters.anemometer",
                    Math.round(w.kmh()), Math.round(w.kmh() / 3.6f), from), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnemometerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModRegistry.ANEMOMETER_BE.get(), AnemometerBlockEntity::tick);
    }
}
