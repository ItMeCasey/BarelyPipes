package com.itmecasey.barelypipes.client;

import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.Ids;
import com.itmecasey.barelypipes.client.model.BundleUnbakedModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;

/** Client-only setup. core-bypass: Barely Core has no code-built block models, so the bundle's is registered here. */
@EventBusSubscriber(modid = BarelyPipes.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    /** Teaches the block state loader the {@code barelypipes:conduit_bundle} model type. */
    @SubscribeEvent
    public static void registerBlockStateModels(RegisterBlockStateModels event) {
        event.registerModel(Ids.mod("conduit_bundle"), BundleUnbakedModel.CODEC);
    }

    /** Call once from the mod's constructor on a client. */
    public static void init() {
        PipesClient.init();
    }
}
