package com.itmecasey.barelypipes.registry;

import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** The block entity types Barely Pipes adds. */
public final class ModBlockEntities {
    public static final Supplier<BlockEntityType<ConduitBundleBlockEntity>> CONDUIT_BUNDLE =
            BarelyCoreRegistrations.register(BarelyPipes.MODID, Registries.BLOCK_ENTITY_TYPE, "conduit_bundle",
                    id -> BarelyCoreRegistrations.blockEntityType(ConduitBundleBlockEntity::new, ModBlocks.CONDUIT_BUNDLE.get()));

    private ModBlockEntities() {
    }

    /** Registers everything above; call once while the mod is being constructed. */
    public static void init() {
    }
}
