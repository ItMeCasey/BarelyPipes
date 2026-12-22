package com.itmecasey.barelypipes.dev;

import com.itmecasey.barelycore.api.storage.BarelyCoreBattery;
import com.itmecasey.barelycore.api.storage.BarelyCoreTank;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The dev test tank: one fluid slot of 100 buckets and an energy buffer of 10 million FE, offered on every side. */
public class TestTankBlockEntity extends BlockEntity {
    public static final int FLUID_CAPACITY = 100_000;
    public static final int ENERGY_CAPACITY = 10_000_000;

    private final BarelyCoreTank tank = new BarelyCoreTank(FLUID_CAPACITY, this::setChanged);
    private final BarelyCoreBattery energy =
            new BarelyCoreBattery(ENERGY_CAPACITY, Integer.MAX_VALUE, Integer.MAX_VALUE, this::setChanged);

    public TestTankBlockEntity(BlockPos pos, BlockState state) {
        super(DevHooks.TEST_TANK_ENTITY.get(), pos, state);
    }

    public BarelyCoreTank tank() {
        return tank;
    }

    public BarelyCoreBattery energy() {
        return energy;
    }
}
