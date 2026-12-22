package com.itmecasey.barelypipes.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelypipes.client.screen.PipeConfigScreen;
import com.itmecasey.barelypipes.registry.ModMenus;

/** Client setup that is the same on every loader. */
public final class PipesClient {
    private PipesClient() {
    }

    /** Call once from the loader's entry point on a client, after {@code PipesCommon.init()}. */
    public static void init() {
        BarelyCoreClient.screen(ModMenus.PIPE_CONFIG, PipeConfigScreen::new);
    }
}
