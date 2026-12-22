package com.itmecasey.barelypipes.client;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelypipes.Ids;
import com.itmecasey.barelypipes.conduit.BundleSkin;
import com.itmecasey.barelypipes.registry.ModBlocks;
import java.util.List;

/** Client-only setup. */
public final class ClientSetup {
    private ClientSetup() {
    }

    /** Call once from the mod's constructor on a client. */
    public static void init() {
        BarelyCoreClient.pipeLook(ModBlocks.CONDUIT_BUNDLE, Ids.mod("block/pipe_node"), BundleSkin.textures(), List.of());
        PipesClient.init();
    }
}
