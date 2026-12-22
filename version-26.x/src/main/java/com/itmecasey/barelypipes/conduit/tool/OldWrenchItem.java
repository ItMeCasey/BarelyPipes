package com.itmecasey.barelypipes.conduit.tool;

import com.itmecasey.barelypipes.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The Pipe Wrench of older versions. The Pipe Tool does its job now, so one found in an inventory turns into that. */
public class OldWrenchItem extends Item {
    public OldWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        if (entity instanceof Player player && !player.level().isClientSide()) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i) == stack) {
                    player.getInventory().setItem(i, new ItemStack(ModItems.PIPE_TOOL.get()));
                }
            }
        }
    }
}
