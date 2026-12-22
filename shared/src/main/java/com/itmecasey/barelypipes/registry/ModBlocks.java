package com.itmecasey.barelypipes.registry;

import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;

/** Every block Barely Pipes adds: the one bundle block that carries every kind of pipe. */
public final class ModBlocks {
    /** The block that carries every kind of pipe; see {@link ConduitBundleBlock}. */
    public static final Supplier<ConduitBundleBlock> CONDUIT_BUNDLE = BarelyCoreRegistrations.register(BarelyPipes.MODID,
            Registries.BLOCK, "conduit_bundle", id -> new ConduitBundleBlock(Props.bundle(id)));

    private ModBlocks() {
    }

    /** Registers everything above; call once while the mod is being constructed. */
    public static void init() {
    }
}
