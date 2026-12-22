package com.itmecasey.barelypipes;

import net.minecraft.resources.ResourceLocation;

/**
 * Builds resource locations. NeoForge for 1.20.1 only has the plain constructor, so both loaders use it here.
 */
public final class Ids {
    private Ids() {
    }

    /** A location in this mod's namespace, such as {@code barelypipes:block/flux_still}. */
    public static ResourceLocation mod(String path) {
        return of(BarelyPipes.MODID, path);
    }

    /** A location in any namespace. */
    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    /**
     * Reads a location written as {@code namespace:path}, as model and recipe files store them.
     * A bare path falls into the {@code minecraft} namespace, the same as in vanilla files.
     */
    public static ResourceLocation parse(String id) {
        return new ResourceLocation(id);
    }
}
