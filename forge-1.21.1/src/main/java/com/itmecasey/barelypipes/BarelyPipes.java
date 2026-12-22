package com.itmecasey.barelypipes;

import com.itmecasey.barelypipes.client.ClientSetup;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/** Entry point for Barely Pipes (Forge 1.21.1): seven pipes that share one bundle block. */
@Mod(BarelyPipes.MODID)
public class BarelyPipes {
    /** Mod id; must match {@code mod_id} in gradle.properties and the mods metadata file. */
    public static final String MODID = "barelypipes";

    /** Shared logger for the mod. */
    public static final Logger LOGGER = LogUtils.getLogger();

    public BarelyPipes(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        PipesCommon.init();
        if (FMLEnvironment.dist.isClient()) {
            ClientSetup.init();
        }
        if (System.getProperty("barelypipes.dev") != null) {
            // Development tools (test tank, self test) exist only in builds made with -PdevTools.
            try {
                Class.forName("com.itmecasey.barelypipes.dev.DevHooks").getMethod("install", IEventBus.class).invoke(null, modEventBus);
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("barelypipes.dev is set but this build has no development tools");
            }
        }
        LOGGER.info("Barely Pipes loaded (Forge 1.21.1)");
    }
}
