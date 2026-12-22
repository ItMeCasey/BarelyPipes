package com.itmecasey.barelypipes.conduit.transfer;

import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack;

/** Compares and resizes fluid stacks; what they carry besides the fluid differs between game versions. */
final class FluidKind {
    private FluidKind() {
    }

    /** Whether two stacks hold the same fluid with the same data, whatever their amounts. */
    static boolean same(BarelyCoreFluidStack a, BarelyCoreFluidStack b) {
        return a.fluid() == b.fluid() && a.components().equals(b.components());
    }

    static BarelyCoreFluidStack of(BarelyCoreFluidStack kind, int amount) {
        return new BarelyCoreFluidStack(kind.fluid(), kind.components(), amount);
    }
}
