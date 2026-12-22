package com.itmecasey.barelypipes.protect;

import com.itmecasey.barelycore.api.event.BarelyCorePermissions;
import com.itmecasey.barelypipes.BarelyPipesConfig;
import com.itmecasey.barelypipes.core.protect.ProtectionAction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Before a tool edits a block, asks whether the player may. Barely Core asks the events claim mods listen to. */
public final class Protection {
    private Protection() {
    }

    /** Whether a player may do something to a block with a tool. Players on the client are not asked. */
    public static boolean mayPlayerAct(@Nullable Player player, BlockPos pos, ProtectionAction action) {
        if (player == null || player.level().isClientSide() || !BarelyPipesConfig.protectionEnabled()) {
            return true;
        }
        return switch (action) {
            case BREAK_BLOCK -> BarelyCorePermissions.mayBreak(player, pos);
            case PLACE_BLOCK -> BarelyCorePermissions.mayPlace(player, pos);
            case USE_BLOCK -> BarelyCorePermissions.mayUse(player, pos);
        };
    }
}
