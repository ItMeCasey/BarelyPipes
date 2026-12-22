package com.itmecasey.barelypipes;

import com.itmecasey.barelypipes.client.ClientSetup;
import com.itmecasey.barelypipes.compat.ae2.Ae2Compat;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Entry point for Barely Pipes on NeoForge: seven pipes that share one bundle block. */
@Mod(BarelyPipes.MODID)
public final class BarelyPipes {
    /** Mod id; must match {@code mod_id} in gradle.properties and the mods metadata file. */
    public static final String MODID = "barelypipes";

    /** Shared logger for the mod. */
    public static final Logger LOGGER = LogUtils.getLogger();

    public BarelyPipes(IEventBus modEventBus, Dist dist) {
        PipesCommon.init();
        // core-bypass: with AE2 installed a bundle's ME pipe is a grid node, found through AE2's own capability.
        modEventBus.addListener(Ae2Compat::registerCapabilities);
        if (dist.isClient()) {
            ClientSetup.init();
        }
        if (System.getProperty("barelypipes.dev") != null) {
            // Development tools (test tank, self test) exist only in builds made with -PdevTools.
            try {
                Class.forName("com.itmecasey.barelypipes.dev.DevHooks").getMethod("install", boolean.class)
                        .invoke(null, dist.isClient());
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("barelypipes.dev is set but this build has no development tools");
            }
        }
        LOGGER.info("Barely Pipes loaded");
    }
}
