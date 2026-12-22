package com.itmecasey.barelypipes.conduit;

import com.itmecasey.barelycore.api.pipe.PipeFace;
import com.itmecasey.barelycore.api.pipe.PipeSkin;
import com.itmecasey.barelypipes.Ids;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeTextures;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * Which textures a bundle's pipes draw with: each type and tier has its own, colored and sized already, and
 * {@link PipeTextures} says which one a face takes. The storage pipe's come from Barely Core, which Barely Storage uses too.
 */
public record BundleSkin(BundleState bundle) implements PipeSkin {
    @Override
    public Identifier part(int lane, String part) {
        return texture(bundle.set().get(lane), bundle.tier(lane), part);
    }

    @Override
    public Identifier arm(int lane, PipeFace arm, PipeFace side, String plain) {
        Face face = Face.byIndex(arm.index());
        return part(lane, PipeTextures.armSide(bundle.set().get(lane), face, Face.byIndex(side.index()), bundle.flow(lane, face)));
    }

    @Override
    public Identifier middle(int lane, int axis, PipeFace side, String plain) {
        return part(lane, PipeTextures.middleSide(bundle, bundle.set().get(lane), axis, Face.byIndex(side.index())));
    }

    @Override
    public Identifier plugSide(int lane, PipeFace plug, PipeFace side) {
        Face face = Face.byIndex(plug.index());
        return part(lane, PipeTextures.plugSide(bundle.set().get(lane), face, Face.byIndex(side.index()), bundle.mode(lane, face)));
    }

    private static Identifier texture(PipeType type, Tier tier, String part) {
        return type == PipeType.STORAGE ? STORAGE_TEXTURES.withSuffix("_" + part)
                : Ids.mod("block/" + PipeTextures.name(type, tier, part));
    }

    /** Every texture a bundle can draw with. */
    public static Collection<Identifier> textures() {
        Set<Identifier> all = new HashSet<>();
        String storage = "pipe_" + PipeType.STORAGE.id() + "_";
        for (String name : PipeTextures.allNames()) {
            all.add(name.startsWith(storage) ? texture(PipeType.STORAGE, Tier.IRON, name.substring(storage.length()))
                    : Ids.mod("block/" + name));
        }
        all.add(CONNECTOR);
        return all;
    }
}
