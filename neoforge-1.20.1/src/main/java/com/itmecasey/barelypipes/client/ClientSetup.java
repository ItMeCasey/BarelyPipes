package com.itmecasey.barelypipes.client;

import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.client.model.BundleGeometryLoader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only setup. core-bypass: Barely Core has no code-built block models, so the bundle's is registered here. */
@Mod.EventBusSubscriber(modid = BarelyPipes.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    /** Call once from the mod's constructor on a client. */
    public static void init() {
        PipesClient.init();
    }

    /** Teaches the model system the {@code barelypipes:conduit_bundle} model type. */
    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        // Forge prefixes the name with the active mod id, giving barelypipes:conduit_bundle.
        event.register("conduit_bundle", new BundleGeometryLoader());
    }
}
