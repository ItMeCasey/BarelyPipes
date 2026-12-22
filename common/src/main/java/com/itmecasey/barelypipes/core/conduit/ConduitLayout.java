package com.itmecasey.barelypipes.core.conduit;

import com.itmecasey.barelycore.api.pipe.PipeBox;
import com.itmecasey.barelycore.api.pipe.PipeFace;
import com.itmecasey.barelycore.api.pipe.PipeLayout;
import java.util.List;

/**
 * Where everything in a conduit bundle is drawn, in pixels. Barely Core's {@link PipeLayout} does the work, so our pipes and
 * Barely Storage's look the same; this class puts a bundle into it and turns its lanes back into pipe types.
 */
public final class ConduitLayout {
    /** What a piece of the bundle is, which decides how it is textured. */
    public enum Kind {
        /** The node of a pipe that turns, splits, ends or stands alone. */
        CORE,
        /** The middle of a pipe that runs straight through: as thick as its arms, with no node. */
        MIDDLE,
        /** A pipe's arm toward one face. */
        ARM,
        /** The shared box around the spots of pipes that change position. */
        JUNCTION,
        /** A layer of the plate on a face that meets a machine. */
        PLATE,
        /** A pipe's plug on that plate. */
        PLUG,
    }

    /**
     * One box of the bundle.
     *
     * @param kind what it is
     * @param box  where it is
     * @param type the pipe it belongs to, or {@code null} for the junction and plates
     * @param face the face an arm, plate or plug points to, or {@code null}
     * @param axis the axis a pipe piece runs along (0 x, 1 y, 2 z), or -1 when it has none
     * @param mode the connection mode of the pipe at a plug's face, or {@code null} for every other piece
     */
    public record Piece(Kind kind, Box box, PipeType type, Face face, int axis, ConnectionMode mode) {
    }

    /**
     * What a click hit.
     *
     * @param pipe the pipe
     * @param face the face its arm or plug points to, or {@code null} for a core or the junction
     * @param kind the kind of piece that was hit ({@link Kind#PLATE} hits resolve to a plug)
     */
    public record Pick(PipeType pipe, Face face, Kind kind) {
    }

    /** A bundle as Barely Core's layout sees it. */
    private record Source(BundleState bundle) implements PipeLayout.Source {
        @Override
        public List<Integer> lanes() {
            return bundle.set().types().stream().map(PipeType::lane).toList();
        }

        @Override
        public boolean connected(int lane, PipeFace face) {
            Face side = Face.byIndex(face.index());
            // Only the storage pipe reaches into a side part.
            return bundle.hasPart(side) ? bundle.set().get(lane) == PipeType.STORAGE : bundle.isConnected(lane, side);
        }

        @Override
        public boolean machine(int lane, PipeFace face) {
            return bundle.isExternal(lane, Face.byIndex(face.index()));
        }

        @Override
        public boolean part(PipeFace face) {
            return bundle.hasPart(Face.byIndex(face.index()));
        }
    }

    private final BundleState bundle;
    private final PipeLayout layout;
    private final List<Piece> pieces;

    private ConduitLayout(BundleState bundle) {
        this.bundle = bundle;
        this.layout = shared(bundle);
        this.pieces = layout.pieces().stream().map(this::piece).toList();
    }

    /** Lays out a bundle from its pipes and connections. */
    public static ConduitLayout of(BundleState bundle) {
        return new ConduitLayout(bundle);
    }

    /** The same layout in Barely Core's terms, for drawing it there. */
    public static PipeLayout shared(BundleState bundle) {
        return PipeLayout.of(new Source(bundle));
    }

    private Piece piece(PipeLayout.Piece piece) {
        PipeType type = type(piece.lane());
        Face face = face(piece.face());
        return new Piece(kind(piece.kind()), box(piece.box()), type, face, piece.axis(),
                piece.kind() == PipeLayout.Kind.PLUG ? bundle.mode(type.lane(), face) : null);
    }

    private PipeType type(int lane) {
        return lane == PipeLayout.NO_LANE ? null : bundle.set().get(lane);
    }

    private static Kind kind(PipeLayout.Kind kind) {
        return Kind.valueOf(kind.name());
    }

    private static Face face(PipeFace face) {
        return face == null ? null : Face.byIndex(face.index());
    }

    private static Box box(PipeBox box) {
        return new Box(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static PipeBox box(Box box) {
        return new PipeBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private Pick pick(PipeLayout.Pick pick) {
        return pick == null ? null : new Pick(type(pick.lane()), face(pick.face()), kind(pick.kind()));
    }

    /** Every piece to draw, in a stable order. */
    public List<Piece> pieces() {
        return pieces;
    }

    /**
     * The boxes to use for the outline and collision: exactly the boxes that are drawn, so the
     * outline hugs every arm, core, junction, plate and plug.
     */
    public List<Box> hitBoxes() {
        return pieces.stream().map(Piece::box).toList();
    }

    /** The arm of a pipe toward a face, as drawn, or {@code null} if it has none there. */
    public Box armOf(PipeType type, Face face) {
        PipeBox arm = layout.armOf(type.lane(), PipeFace.byIndex(face.index()));
        return arm == null || type(type.lane()) != type ? null : box(arm);
    }

    /** The plate on a face, or {@code null} if no pipe meets a machine there. */
    public Box plateOf(Face face) {
        PipeBox plate = layout.plateOf(PipeFace.byIndex(face.index()));
        return plate == null ? null : box(plate);
    }

    /**
     * The piece a point on the bundle's surface belongs to, using the drawn boxes. A plug beats an
     * arm, an arm beats a core, and a point on a plate belongs to the nearest plug on that plate.
     *
     * @return the pick, or {@code null} if the point is not on any piece
     */
    public Pick pick(double x, double y, double z) {
        return pick(layout.pick(x, y, z));
    }

    /** The pick of a ray through the bundle: the first drawn box it enters, or {@code null} if it misses. */
    public Pick pick(double ox, double oy, double oz, double dx, double dy, double dz) {
        return pick(layout.pick(ox, oy, oz, dx, dy, dz));
    }

    /**
     * The pipe a point belongs to, for wrench and tool targeting: the pipe whose drawn piece the
     * point is on, or else the nearest pipe; ties go to the lower lane.
     *
     * @return the pipe, or {@code null} if the bundle is empty
     */
    public PipeType nearestPipe(double x, double y, double z) {
        return type(layout.nearestLane(x, y, z));
    }

    /** 0 for x, 1 for y, 2 for z. */
    static int axisOf(Face face) {
        return PipeLayout.axisOf(PipeFace.byIndex(face.index()));
    }

    /** The part of a plug's box that can be seen: its first pixel against the block face is under the plate. */
    public static Box visiblePlug(Box plug, Face face) {
        return box(PipeLayout.visiblePlug(box(plug), PipeFace.byIndex(face.index())));
    }

    /**
     * The box of the arrow overlay on one side face of a plug: the {@link #visiblePlug visible part} of the plug, a hair taller
     * toward {@code side} so the overlay lies just above the plug's own face and the two never fight for the same depth.
     */
    public static Box plugOverlayBox(Box plug, Face plugFace, Face side) {
        return box(PipeLayout.plugOverlayBox(box(plug), PipeFace.byIndex(plugFace.index()), PipeFace.byIndex(side.index())));
    }
}
