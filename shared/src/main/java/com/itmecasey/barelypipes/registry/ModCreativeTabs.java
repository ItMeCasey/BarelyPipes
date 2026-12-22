package com.itmecasey.barelypipes.registry;

import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.PipeTiers;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;

/** The creative tab Barely Pipes adds. */
public final class ModCreativeTabs {
    public static final Supplier<CreativeModeTab> MAIN = BarelyCoreTabs.register(BarelyPipes.MODID, "main",
            Component.translatable("itemGroup." + BarelyPipes.MODID), ModItems.pipe(PipeType.ITEM, Tier.IRON),
            ModCreativeTabs::fill);

    private ModCreativeTabs() {
    }

    private static void fill(CreativeModeTab.Output output) {
        for (PipeType type : PipeType.values()) {
            if (PipeTiers.isTiered(type)) {
                for (Tier tier : Tier.values()) {
                    output.accept(ModItems.pipe(type, tier).get());
                }
            } else {
                output.accept(ModItems.pipe(type, Tier.IRON).get());
            }
        }
        output.accept(ModItems.PIPE_TOOL.get());
        output.accept(ModItems.SPEED_UPGRADE.get());
        output.accept(ModItems.CAPACITY_UPGRADE.get());
        output.accept(ModItems.FILTER_UPGRADE.get());
        output.accept(ModItems.PRIORITY_UPGRADE.get());
    }

    /** Registers the tab; call once while the mod is being constructed. */
    public static void init() {
    }
}
