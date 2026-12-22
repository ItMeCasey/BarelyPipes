package com.itmecasey.barelypipes.conduit.tool;

import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.ConnectorSettings;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.RunPlanner;
import com.itmecasey.barelypipes.core.conduit.ToolMode;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Everything the Pipe Tool remembers, kept on the item stack: its mode, copied connector settings and
 * the start of a pending run. All reads and writes go through here, so the storage
 * (custom data in this version; 26.1 reads it through optional getters) can be swapped without touching the tool's logic.
 */
public final class ToolStackData {
    private static final String KEY_MODE = "mode";
    private static final String KEY_COPIED = "settings";
    private static final String KEY_RUN = "run";
    private static final String KEY_X = "x";
    private static final String KEY_Y = "y";
    private static final String KEY_Z = "z";
    private static final String KEY_PIPE = "pipe";
    private static final String KEY_TIER = "tier";
    private static final String KEY_DIMENSION = "dimension";

    private ToolStackData() {
    }

    /** The remembered start of a run. */
    public record RunStart(RunPlanner.Pos pos, PipeType pipe, Tier tier, String dimension) {
    }

    /** The stack's mode; see {@link ToolMode#byName}. */
    public static ToolMode mode(ItemStack stack) {
        String name = read(stack).getStringOr(KEY_MODE, "");
        return ToolMode.byName(name);
    }

    /** Changes the mode. A pending run only makes sense in its own mode, so it is forgotten. */
    public static void setMode(ItemStack stack, ToolMode mode) {
        update(stack, tag -> {
            tag.putString(KEY_MODE, mode.name().toLowerCase(Locale.ROOT));
            tag.remove(KEY_RUN);
        });
        // The light on the icon has a color for each mode.
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(java.util.List.of(), java.util.List.of(),
                java.util.List.of(mode.name().toLowerCase(Locale.ROOT)), java.util.List.of()));
    }

    /** The connector settings last copied, or {@code null} if nothing was copied. */
    public static ConnectorSettings copied(ItemStack stack) {
        return ConnectorSettings.decode(read(stack).getStringOr(KEY_COPIED, ""));
    }

    /** Remembers a connector's settings. */
    public static void setCopied(ItemStack stack, ConnectorSettings settings) {
        update(stack, tag -> tag.putString(KEY_COPIED, settings.encode()));
    }

    /** The pending run start, or {@code null} if none is remembered. */
    public static RunStart runStart(ItemStack stack) {
        CompoundTag run = read(stack).getCompound(KEY_RUN).orElse(null);
        if (run == null) {
            return null;
        }
        String pipe = run.getStringOr(KEY_PIPE, "");
        for (PipeType type : PipeType.values()) {
            if (type.name().equals(pipe)) {
                return new RunStart(new RunPlanner.Pos(run.getIntOr(KEY_X, 0), run.getIntOr(KEY_Y, 0), run.getIntOr(KEY_Z, 0)),
                        type, tier(run), run.getStringOr(KEY_DIMENSION, ""));
            }
        }
        return null;
    }

    private static Tier tier(CompoundTag run) {
        return Tier.values()[Math.max(0, Math.min(Tier.values().length - 1, run.getIntOr(KEY_TIER, 0)))];
    }

    /** Remembers where a run started and which pipe it is made of. */
    public static void setRunStart(ItemStack stack, RunStart start) {
        update(stack, tag -> {
            CompoundTag run = new CompoundTag();
            run.putInt(KEY_X, start.pos().x());
            run.putInt(KEY_Y, start.pos().y());
            run.putInt(KEY_Z, start.pos().z());
            run.putString(KEY_PIPE, start.pipe().name());
            run.putInt(KEY_TIER, start.tier().ordinal());
            run.putString(KEY_DIMENSION, start.dimension());
            tag.put(KEY_RUN, run);
        });
    }

    /** Forgets the pending run start. */
    public static void clearRunStart(ItemStack stack) {
        update(stack, tag -> tag.remove(KEY_RUN));
    }

    private static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void update(ItemStack stack, Consumer<CompoundTag> change) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, change);
    }
}
