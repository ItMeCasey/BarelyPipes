package com.itmecasey.barelypipes.core.conduit;

import com.itmecasey.barelypipes.core.Tier;
import java.util.ArrayList;
import java.util.List;

/**
 * Which pipe texture goes on which face of a conduit bundle. The textures (made by
 * {@code scripts/make_textures.py}) are colored already and sized to their part, so the model
 * never tints, rotates or flips them: it only picks the file.
 *
 * <p>Every pipe part has a V file, whose length runs down the texture, and an H file, whose length
 * runs across it. Which one a side face takes depends only on the pipe's axis and the face:
 *
 * <pre>
 *   pipe axis | up, down | north, south | east, west
 *   x         | H        | H            | (end)
 *   y         | (end)    | V            | V
 *   z         | V        | (end)        | H
 * </pre>
 *
 * <p>Names are {@code pipe_<type>_<part>[_t1..t3]}: only fluid, item, energy and gas pipes have a tier suffix.
 */
public final class PipeTextures {
    /** The length of an arm, in pixels; an arm texture covers this length. */
    public static final double ARM_LENGTH = 6.5;

    /** The parts every pipe has. */
    private static final List<String> PARTS = List.of("arm_v", "arm_h", "arm_end", "core_v", "core_h", "core_end", "plug_v", "plug_h");
    /** The working arms of a pipe whose contents move one way or the other. */
    private static final List<String> FLOW_ARMS = List.of("arm_v_up", "arm_v_down", "arm_h_left", "arm_h_right");
    /** The working arms of a pipe that has no direction. */
    private static final List<String> ON_ARMS = List.of("arm_v_on", "arm_h_on");
    /** The connector's glyph without chevrons: its end, a connector that is off, and the item icon. */
    public static final String PLUG_FACE = "plug";
    /** The connector's glyph with chevrons beside it that point one way, or both ways when open. */
    public static final List<String> PLUG_ARROW_FACES = List.of("plug_up", "plug_down", "plug_left", "plug_right", "plug_both_v", "plug_both_h");

    private PipeTextures() {
    }

    /**
     * The part for one side face of a plug: the glyph with chevrons that point into the pipe for a mode that pulls, out of it
     * for one that pushes and both ways when open; the plain glyph when the connection is off or the pipe has no direction.
     *
     * @param plugFace the face the plug sits on (its neighbor is that way, the core the other)
     * @param side     one of the plug's four side faces
     * @return the part, or {@code null} for the plug's two ends
     */
    public static String plugSide(PipeType type, Face plugFace, Face side, ConnectionMode mode) {
        int axis = ConduitLayout.axisOf(plugFace);
        if (isEnd(axis, side)) {
            return null;
        }
        if (type == PipeType.ME || type == PipeType.DENSE_ME || mode == null) {
            return PLUG_FACE;
        }
        return switch (mode) {
            case OPEN -> vertical(axis, side) ? "plug_both_v" : "plug_both_h";
            case EXPORT -> "plug_" + way(plugFace, side);
            case IMPORT -> "plug_" + way(plugFace.opposite(), side);
            default -> PLUG_FACE;
        };
    }

    /** The part for one side face of an arm, by what moves through it. */
    public static String armSide(PipeType type, Face armFace, Face side, PipeFlow flow) {
        String plain = vertical(ConduitLayout.axisOf(armFace), side) ? "arm_v" : "arm_h";
        if (flow == PipeFlow.NONE) {
            return plain;
        }
        if (!hasDirection(type)) {
            return plain + "_on";
        }
        return flow == PipeFlow.ON ? plain : plain + "_" + way(flow == PipeFlow.OUT ? armFace : armFace.opposite(), side);
    }

    /**
     * The part for one side face of the middle of a straight pipe. It carries on the arm that the contents leave through, so
     * what moves is seen all the way through the block.
     *
     * @param axis the axis the pipe runs along
     */
    public static String middleSide(BundleState bundle, PipeType type, int axis, Face side) {
        Face low = axis == 0 ? Face.WEST : axis == 1 ? Face.DOWN : Face.NORTH;
        PipeFlow flow = bundle.flow(type.lane(), low);
        Face arm = flow == PipeFlow.IN || flow == PipeFlow.NONE ? low.opposite() : low;
        PipeFlow through = flow == PipeFlow.NONE || bundle.flow(type.lane(), low.opposite()) == PipeFlow.NONE ? PipeFlow.NONE
                : flow == PipeFlow.IN ? PipeFlow.OUT : flow;
        return armSide(type, arm, side, through);
    }

    /** Whether a working pipe of this type shows which way its contents move. */
    public static boolean hasDirection(PipeType type) {
        return tiered(type);
    }

    /** Where a direction points in the texture of a side face: up, down, left or right (the default face UVs). */
    private static String way(Face toward, Face side) {
        boolean positive = toward.stepX() + toward.stepY() + toward.stepZ() > 0;
        if (vertical(ConduitLayout.axisOf(toward), side)) {
            // Seen from above, the texture's top is toward -z.
            return positive != (side == Face.UP) ? "up" : "down";
        }
        return positive != (side == Face.EAST || side == Face.NORTH) ? "right" : "left";
    }

    /** Whether a pipe type comes in tiers; redstone, ME, dense ME and storage pipes have a single set. */
    public static boolean tiered(PipeType type) {
        return PipeTiers.isTiered(type);
    }

    /** The texture name (without folder) of a part of a pipe of the given type and tier, such as {@code pipe_item_arm_v_t2}. */
    public static String name(PipeType type, Tier tier, String part) {
        String base = "pipe_" + type.id() + "_" + part;
        return tiered(type) ? base + "_" + tier.suffix() : base;
    }

    /** Every pipe texture name, for loading them all when the model is baked. */
    public static List<String> allNames() {
        List<String> names = new ArrayList<>();
        for (PipeType type : PipeType.values()) {
            List<String> parts = new ArrayList<>(PARTS);
            parts.addAll(hasDirection(type) ? FLOW_ARMS : ON_ARMS);
            parts.add(PLUG_FACE);
            parts.addAll(PLUG_ARROW_FACES);
            for (Tier tier : tiered(type) ? List.of(Tier.values()) : List.of(Tier.IRON)) {
                for (String part : parts) {
                    names.add(name(type, tier, part));
                }
            }
        }
        return names;
    }

    /** Whether a face lies across the pipe (an end) rather than along it. */
    public static boolean isEnd(int axis, Face face) {
        return ConduitLayout.axisOf(face) == axis;
    }

    /**
     * Whether a side face of a pipe running along {@code axis} (0 x, 1 y, 2 z) takes the V file;
     * otherwise it takes the H file. Not meant for end faces.
     */
    public static boolean vertical(int axis, Face face) {
        return switch (axis) {
            case 1 -> true;
            case 2 -> face == Face.UP || face == Face.DOWN;
            default -> false;
        };
    }

    /**
     * The UV rectangle (u1, v1, u2, v2, in the usual 0 to 16 range) for a side of an arm
     * {@code lengthPx} pixels long: the part of the texture that matches the arm, so its pixels
     * keep their size whatever the arm's length.
     */
    public static float[] armUv(boolean vertical, double lengthPx) {
        float span = (float) (16.0 * Math.max(0.0, Math.min(lengthPx, ARM_LENGTH)) / ARM_LENGTH);
        return vertical ? new float[] {0, 0, 16, span} : new float[] {0, 0, span, 16};
    }
}
