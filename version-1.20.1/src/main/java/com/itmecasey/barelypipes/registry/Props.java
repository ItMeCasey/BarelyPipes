package com.itmecasey.barelypipes.registry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The properties of the mod's items and its block, which are built a little differently in each game version. */
final class Props {
    private Props() {
    }

    static Item.Properties item(ResourceLocation id) {
        return new Item.Properties();
    }

    static BlockBehaviour.Properties bundle(ResourceLocation id) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(1.0F, 3.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .dynamicShape()
                .isViewBlocking((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false);
    }
}
