package com.itmecasey.barelypipes.conduit;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;

/** What the bundle block needs in this game version and not in others: a codec. */
abstract class BundleBlockBase extends BaseEntityBlock {
    private static final MapCodec<ConduitBundleBlock> CODEC = simpleCodec(ConduitBundleBlock::new);

    BundleBlockBase(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
}
