package com.itmecasey.barelypipes.conduit.config;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;

/** The name a player knows a fluid by. */
final class FluidNames {
    private FluidNames() {
    }

    /** The name of the fluid's block, or its id for a fluid that cannot be placed. */
    static Component of(Fluid fluid) {
        Block block = fluid.defaultFluidState().createLegacyBlock().getBlock();
        return block == Blocks.AIR ? Component.literal(BuiltInRegistries.FLUID.getKey(fluid).toString()) : block.getName();
    }
}
