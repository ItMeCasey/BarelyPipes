package com.itmecasey.barelypipes.compat.mekanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Mekanism has no Forge build for this Minecraft version, so gas pipes find nothing to attach to. */
public final class MekanismCompat {
    private MekanismCompat() {
    }

    public static boolean loaded() {
        return false;
    }

    public static boolean offersChemicals(Level level, BlockPos pos, Direction side) {
        return false;
    }
}
