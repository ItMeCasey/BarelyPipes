package com.itmecasey.barelypipes.core.conduit;

/** What the Pipe Tool does when it is used, in the order the player cycles through them. */
public enum ToolMode {
    /** Cycle the mode of the clicked pipe at the clicked side; sneaking takes that one pipe out. */
    WRENCH,
    /** Paste the remembered connector settings onto the clicked connector; sneaking copies them. */
    SETTINGS,
    /** Lay a straight run of pipe between two clicks; sneaking forgets the first click. */
    BUILD;

    /** The next mode in the cycle. */
    public ToolMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** The mode saved under a name, including the names of the old Conduit Tool's modes; {@link #WRENCH} when unknown. */
    public static ToolMode byName(String name) {
        return switch (name) {
            case "settings", "copy", "paste" -> SETTINGS;
            case "build" -> BUILD;
            default -> WRENCH;
        };
    }
}
