package com.itmecasey.barelypipes;

import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.conduit.tool.PipeToolItem;
import com.itmecasey.barelypipes.core.script.ModJsBridge;
import com.itmecasey.barelypipes.core.script.PipeScripts;
import com.itmecasey.barelypipes.registry.ModBlockEntities;
import com.itmecasey.barelypipes.registry.ModBlocks;
import com.itmecasey.barelypipes.registry.ModCreativeTabs;
import com.itmecasey.barelypipes.registry.ModItems;
import com.itmecasey.barelypipes.registry.ModMenus;

/** What the mod sets up the same way on every loader, through Barely Core. */
public final class PipesCommon {
    private PipesCommon() {
    }

    /** Call once from the loader's entry point, while the mod is being constructed. */
    public static void init() {
        BarelyPipesConfig.init();
        ModBlocks.init();
        ModBlockEntities.init();
        ModItems.init();
        ModMenus.init();
        ModCreativeTabs.init();
        // A fluid pipe's Open and Import faces take fluid from other mods' pipes and pumps.
        BarelyCoreStorages.exposeFluidStorage(ModBlockEntities.CONDUIT_BUNDLE, ConduitBundleBlockEntity::fluidInlet);
        PipeToolItem.init();
        // Optional ModJS scripting: the global BarelyPipes, only when ModJS is installed (see docs/scripting.md).
        ModJsBridge.install(PipeScripts.API);
    }
}
