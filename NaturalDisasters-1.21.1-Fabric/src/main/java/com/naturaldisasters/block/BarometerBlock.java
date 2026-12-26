package com.naturaldisasters.block;

import com.mojang.serialization.MapCodec;
import com.naturaldisasters.weather.LocalWeather;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Aneroid barometer: the needle drops from "very dry" to "storm" as storms, hurricanes and tornadoes approach.
 * Comparators read it (15 = storm, 0 = very dry), so it can drive alarms or close shutters.
 */
public class BarometerBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BarometerBlock> CODEC = simpleCodec(BarometerBlock::new);
    public static final IntegerProperty READING = IntegerProperty.create("reading", 0, 4);
    private static final int INTERVAL = 40;

    public BarometerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(READING, 3));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, READING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int reading = LocalWeather.barometer(level, pos);
        if (reading != state.getValue(READING)) level.setBlock(pos, state.setValue(READING, reading), 3);
        level.scheduleTick(pos, this, INTERVAL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.naturaldisasters.barometer",
                    Component.translatable("message.naturaldisasters.barometer." + state.getValue(READING))), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return Math.round((4 - state.getValue(READING)) * 15f / 4f);
    }
}
