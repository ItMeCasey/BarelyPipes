package com.itmecasey.barelypipes.core.conduit;

/** What moves through a pipe's arm right now, which is only for show: it is never saved. */
public enum PipeFlow {
    /** Nothing. */
    NONE,
    /** Something moves away from the middle of the block, toward the arm's face. */
    OUT,
    /** Something moves from the arm's face toward the middle of the block. */
    IN,
    /** The pipe is working, but what it does has no direction. */
    ON;

    /** Bits one flow takes in a packed lane. */
    static final int BITS = 2;

    /** The flow at a face of a lane packed by {@link #pack}. */
    public static PipeFlow at(int packed, Face face) {
        return values()[(packed >> (face.index() * BITS)) & 3];
    }

    /** {@code packed} with the flow at one face replaced. */
    public static int with(int packed, Face face, PipeFlow flow) {
        int shift = face.index() * BITS;
        return (packed & ~(3 << shift)) | (flow.ordinal() << shift);
    }

    /** A lane with the same flow at every face. */
    public static int pack(PipeFlow flow) {
        int packed = 0;
        for (Face face : Face.values()) {
            packed = with(packed, face, flow);
        }
        return packed;
    }
}
