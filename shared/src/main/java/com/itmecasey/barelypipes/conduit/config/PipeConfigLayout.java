package com.itmecasey.barelypipes.conduit.config;

import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.DistributionMode;
import com.itmecasey.barelypipes.core.conduit.EndpointFilter;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import java.util.ArrayList;
import java.util.List;

/**
 * Where everything sits on the pipe screen, in pixels from the top left corner of the panel. The menu needs the slot
 * positions and the screen needs the rest, and both must agree, so they are worked out here once from the pipe type and
 * tier. Nothing in this class touches the game.
 *
 * <p>Under Barely Core's title bar: the face modes on the left and the distribution modes on the right, the throughput
 * and the side's name, the upgrade slots with this face's Filter and Priority places at the right end, and the player
 * inventory. While a Filter or Priority upgrade is installed, a window to the right holds its controls.
 */
public final class PipeConfigLayout {
    /** A rectangle in panel pixels. */
    public record Rect(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }

        public boolean overlaps(Rect other) {
            return x < other.x + other.width && x + width > other.x
                    && y < other.y + other.height && y + height > other.y;
        }
    }

    public static final int WIDTH = 176;
    /** The size of a slot frame; the item sits one pixel inside it. */
    public static final int SLOT = 18;
    /** The side of Barely Core's glyph buttons. */
    public static final int BUTTON = 12;

    private static final int MARGIN = 7;
    private static final int BUTTON_PITCH = 15;
    private static final int MODES_Y = 20;
    private static final int RATE_Y = 37;
    private static final int UPGRADES_Y = 50;
    /** From the top of the inventory frames to the bottom of the panel: three rows, a gap, the hotbar, a margin. */
    private static final int INVENTORY_HEIGHT = 83;
    private static final int HOTBAR_OFFSET = 58;

    /** Left edge of the side window, two pixels clear of the panel. */
    public static final int SIDE_X = WIDTH + 2;
    private static final int SIDE_MARGIN = 6;
    /** Width of the side window: a 3 by 3 grid of slots with a margin each side. */
    public static final int SIDE_WIDTH = 2 * SIDE_MARGIN + 3 * SLOT;
    private static final int SIDE_TOP = 8;
    private static final int FILTER_GRID_Y = SIDE_TOP + BUTTON + 4;
    private static final int FILTER_BOTTOM = FILTER_GRID_Y + 3 * SLOT + SIDE_MARGIN;

    private final List<Rect> modeButtons = new ArrayList<>();
    private final List<Rect> distributionButtons = new ArrayList<>();
    private final int upgradeSlots;
    private final int inventoryFrameY;
    private final boolean filterSlot;
    private final boolean prioritySlot;

    private PipeConfigLayout(PipeType type, Tier tier) {
        for (int i = 0; i < PipeConfigActions.supportedModes(type).size(); i++) {
            modeButtons.add(new Rect(MARGIN + i * BUTTON_PITCH, MODES_Y, BUTTON, BUTTON));
        }
        if (PipeConfigActions.supportsDistribution(type)) {
            int count = DistributionMode.values().length;
            int left = WIDTH - MARGIN - BUTTON - (count - 1) * BUTTON_PITCH;
            for (int i = 0; i < count; i++) {
                distributionButtons.add(new Rect(left + i * BUTTON_PITCH, MODES_Y, BUTTON, BUTTON));
            }
        }
        upgradeSlots = PipeConfigActions.upgradeSlots(type, tier);
        // Every pipe that takes these also takes ordinary upgrades, so the row is always there for them.
        filterSlot = upgradeSlots > 0 && EndpointSettings.supportsFilter(type);
        prioritySlot = upgradeSlots > 0 && EndpointSettings.supportsPriority(type);
        inventoryFrameY = upgradeSlots > 0 ? UPGRADES_Y + SLOT + 5 : UPGRADES_Y + 1;
    }

    /** The layout for one pipe at one tier. */
    public static PipeConfigLayout of(PipeType type, Tier tier) {
        return new PipeConfigLayout(type, tier);
    }

    public int width() {
        return WIDTH;
    }

    public int height() {
        return inventoryFrameY + INVENTORY_HEIGHT;
    }

    /** One button per supported mode, in the order of {@link PipeConfigActions#supportedModes}. */
    public List<Rect> modeButtons() {
        return modeButtons;
    }

    public boolean hasDistribution() {
        return !distributionButtons.isEmpty();
    }

    /** One button per {@link DistributionMode}; empty for pipes without distribution. */
    public List<Rect> distributionButtons() {
        return distributionButtons;
    }

    /** The line with the throughput on the left and the side's name on the right. */
    public Rect rateRow() {
        return new Rect(MARGIN, RATE_Y, WIDTH - 2 * MARGIN, 9);
    }

    /** How many upgrade slots there are; 0 for pipes that take none. */
    public int upgradeSlotCount() {
        return upgradeSlots;
    }

    /** X of the item inside upgrade slot {@code index}; the frame is one pixel further out. */
    public int upgradeSlotX(int index) {
        return MARGIN + 1 + index * SLOT;
    }

    /** Y of the item inside the upgrade slots. */
    public int upgradeSlotY() {
        return UPGRADES_Y + 1;
    }

    /** Whether the upgrade row has a place for a Filter upgrade at this face. */
    public boolean hasFilterSlot() {
        return filterSlot;
    }

    /** Whether the upgrade row has a place for a Priority upgrade at this face. */
    public boolean hasPrioritySlot() {
        return prioritySlot;
    }

    /** The frame of the Priority upgrade's place: the last one in the upgrade row. */
    public Rect priorityUpgradeSlot() {
        return new Rect(WIDTH - MARGIN - SLOT, UPGRADES_Y, SLOT, SLOT);
    }

    /** The frame of the Filter upgrade's place, left of the Priority one. */
    public Rect filterUpgradeSlot() {
        return new Rect(WIDTH - MARGIN - 2 * SLOT, UPGRADES_Y, SLOT, SLOT);
    }

    /** The whitelist and blacklist toggle, at the top of the side window. */
    public Rect filterModeButton() {
        return new Rect(SIDE_X + SIDE_MARGIN, SIDE_TOP, BUTTON, BUTTON);
    }

    /** How many ghost slots the filter has; the same for item and fluid pipes. */
    public int filterSlotCount() {
        return EndpointFilter.SLOTS;
    }

    /** The frame of one ghost slot of the filter, row by row in a 3 by 3 grid. */
    public Rect filterSlot(int index) {
        return new Rect(SIDE_X + SIDE_MARGIN + (index % 3) * SLOT, FILTER_GRID_Y + (index / 3) * SLOT, SLOT, SLOT);
    }

    /** The priority's number between its minus and plus: under the filter, or at the top when there is none. */
    public Rect priorityStepper(boolean belowFilter) {
        return new Rect(SIDE_X + SIDE_MARGIN, belowFilter ? FILTER_BOTTOM : SIDE_TOP, 3 * SLOT, BUTTON);
    }

    /** The side window for what is installed, or {@code null} when nothing is. */
    public Rect sidePanel(boolean filter, boolean priority) {
        if (!filter && !priority) {
            return null;
        }
        return new Rect(SIDE_X, 0, SIDE_WIDTH,
                priority ? priorityStepper(filter).y() + BUTTON + SIDE_MARGIN : FILTER_BOTTOM);
    }

    /** X of the first column of the player inventory (and the hotbar). */
    public int inventoryX() {
        return MARGIN + 1;
    }

    /** Y of the top row of the player inventory. */
    public int inventoryY() {
        return inventoryFrameY + 1;
    }

    /** Y of the hotbar. */
    public int hotbarY() {
        return inventoryFrameY + HOTBAR_OFFSET + 1;
    }
}
