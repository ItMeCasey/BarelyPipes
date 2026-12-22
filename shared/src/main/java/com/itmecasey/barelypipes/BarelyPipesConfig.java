package com.itmecasey.barelypipes;

import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import java.util.function.Supplier;

/** The common configuration, stored in {@code barelypipes-common.toml}. */
public final class BarelyPipesConfig {
    private static final Supplier<Boolean> DEBUG_LOGGING;
    private static final Supplier<Boolean> PROTECTION_ENABLED;
    private static final Supplier<Boolean> ANIMATE_PIPES;
    /** Values may only be read once the file has loaded. */
    private static volatile boolean loaded;

    static {
        var config = BarelyCoreConfigs.builder(BarelyPipes.MODID, BarelyCoreConfigs.Side.LOCAL, "barelypipes-common.toml");
        DEBUG_LOGGING = config.comment("Log extra detail about pipe networks.").define("debugLogging", false);
        PROTECTION_ENABLED = config
                .comment("Before the Pipe Tool changes or removes pipes, ask the standard permission events that claim mods veto.")
                .define("protectionEnabled", true);
        ANIMATE_PIPES = config.comment("Show on the pipes when something moves through them.").define("animatePipes", true);
        config.onChange(() -> loaded = true).register();
    }

    private BarelyPipesConfig() {
    }

    /** Defines the file; call once while the mod is being constructed. */
    static void init() {
    }

    /** Whether the Pipe Tool asks the claim checks before it acts. */
    public static boolean protectionEnabled() {
        return PROTECTION_ENABLED.get();
    }

    /** Whether working pipes look different from resting ones on this client. */
    public static boolean animatePipes() {
        return !loaded || ANIMATE_PIPES.get();
    }

    /** Whether to log extra detail. */
    public static boolean debugLogging() {
        return loaded && DEBUG_LOGGING.get();
    }
}
