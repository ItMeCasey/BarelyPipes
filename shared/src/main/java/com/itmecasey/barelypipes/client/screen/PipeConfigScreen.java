package com.itmecasey.barelypipes.client.screen;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.client.widget.GhostSlot;
import com.itmecasey.barelycore.api.client.widget.GlyphButton;
import com.itmecasey.barelycore.api.client.widget.NumberStepper;
import com.itmecasey.barelycore.api.client.widget.ToggleGlyphButton;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.barelycore.api.layout.Rect;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import com.itmecasey.barelypipes.conduit.config.PipeConfigActions;
import com.itmecasey.barelypipes.conduit.config.PipeConfigLayout;
import com.itmecasey.barelypipes.conduit.config.PipeConfigMenu;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.DistributionMode;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.PriorityPlanner;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The settings of one pipe at one side of a bundle. Barely Core draws the window, its title bar and every control;
 * {@link PipeConfigLayout} says where they go. While a Filter or Priority upgrade is installed at this side, a second
 * window to the right shows its controls.
 */
public class PipeConfigScreen extends CoreContainerScreen<PipeConfigMenu> {
    private static final String KEY = "screen.barelypipes.pipe_config.";

    private final PipeConfigLayout layout;
    private final List<GhostSlot> filterSlots = new ArrayList<>();
    private final Map<AbstractWidget, Component> named = new IdentityHashMap<>();
    private ToggleGlyphButton filterMode;
    private NumberStepper priority;

    public PipeConfigScreen(PipeConfigMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.layout().width(), menu.layout().height());
        this.layout = menu.layout();
    }

    @Override
    protected void initWidgets() {
        List<ConnectionMode> modes = PipeConfigActions.supportedModes(menu.pipe());
        for (int i = 0; i < modes.size(); i++) {
            ConnectionMode mode = modes.get(i);
            button(layout.modeButtons().get(i), glyph(mode), Component.translatable("connection_mode.barelypipes." + id(mode)),
                    () -> menu.mode() == mode, PipeConfigMenu.modeButton(mode));
        }
        for (int i = 0; i < layout.distributionButtons().size(); i++) {
            DistributionMode mode = DistributionMode.values()[i];
            button(layout.distributionButtons().get(i), Glyph.named("dist_" + id(mode)),
                    Component.translatable("distribution_mode.barelypipes." + id(mode)),
                    () -> menu.distribution() == mode, PipeConfigMenu.distributionButton(mode));
        }

        filterSlots.clear();
        named.clear();
        filterMode = null;
        priority = null;
        if (layout.hasFilterSlot()) {
            upgradePlace(layout.filterUpgradeSlot(), EndpointSettings.Upgrade.FILTER, PipeConfigMenu.FILTER_UPGRADE_BUTTON);
            PipeConfigLayout.Rect at = layout.filterModeButton();
            filterMode = addRenderableWidget(new ToggleGlyphButton(panelLeft() + at.x(), panelTop() + at.y(), at.width(),
                    menu::isWhitelist, Glyph.FILTER_WHITELIST, Glyph.FILTER_BLACKLIST,
                    Component.translatable(KEY + "filter_whitelist"), Component.translatable(KEY + "filter_blacklist"),
                    () -> sendButton(PipeConfigMenu.FILTER_MODE_BUTTON)));
            for (int i = 0; i < layout.filterSlotCount(); i++) {
                int slot = i;
                PipeConfigLayout.Rect place = layout.filterSlot(i);
                filterSlots.add(addRenderableWidget(new GhostSlot(panelLeft() + place.x(), panelTop() + place.y(),
                        () -> menu.filterStack(slot), ItemStack.EMPTY,
                        () -> sendButton(PipeConfigMenu.filterSlotButton(slot)), Component.translatable(KEY + "filter_slot"))));
            }
        }
        if (layout.hasPrioritySlot()) {
            upgradePlace(layout.priorityUpgradeSlot(), EndpointSettings.Upgrade.PRIORITY, PipeConfigMenu.PRIORITY_UPGRADE_BUTTON);
            PipeConfigLayout.Rect at = layout.priorityStepper(false);
            priority = addRenderableWidget(new NumberStepper(panelLeft() + at.x(), panelTop() + at.y(), at.width(),
                    PriorityPlanner.MIN, PriorityPlanner.MAX, menu::priority, this::stepPriority,
                    Component.translatable(KEY + "priority", menu.priority())));
        }
        addExtraArea(() -> {
            PipeConfigLayout.Rect side = layout.sidePanel(menu.hasFilter(), menu.hasPriority());
            return side == null ? new Rect(panelLeft(), panelTop(), 0, 0)
                    : new Rect(panelLeft() + side.x(), panelTop() + side.y(), side.width(), side.height());
        });
        updateWidgets();
    }

    private void button(PipeConfigLayout.Rect at, Glyph glyph, Component name,
            java.util.function.BooleanSupplier selected, int id) {
        addRenderableWidget(GlyphButton.plain(panelLeft() + at.x(), panelTop() + at.y(), at.width(),
                glyph, selected, () -> sendButton(id), name));
    }

    private static String id(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Players read import and export from the machine's side, the code and saved pipes from the pipe's: a mode that pushes into the
     * machine is shown as Import, one that pulls out of it as Export. The names are swapped the same way in the lang file.
     */
    private static Glyph glyph(ConnectionMode mode) {
        return switch (mode) {
            case IMPORT -> Glyph.MODE_EXPORT;
            case EXPORT -> Glyph.MODE_IMPORT;
            default -> Glyph.named("mode_" + id(mode));
        };
    }

    private void upgradePlace(PipeConfigLayout.Rect at, EndpointSettings.Upgrade upgrade, int id) {
        ItemStack stack = PipeConfigActions.endpointUpgradeStack(upgrade);
        boolean filter = upgrade == EndpointSettings.Upgrade.FILTER;
        GhostSlot slot = addRenderableWidget(new GhostSlot(panelLeft() + at.x(), panelTop() + at.y(),
                () -> (filter ? menu.hasFilter() : menu.hasPriority()) ? stack : ItemStack.EMPTY, stack,
                () -> sendButton(id), stack.getHoverName()));
        slot.setTooltip(Tooltip.create(stack.getHoverName()));
    }

    /** The server steps the number by one, so only the direction is sent. */
    private void stepPriority(int wanted) {
        if (wanted != menu.priority()) {
            sendButton(wanted > menu.priority() ? PipeConfigMenu.PRIORITY_UP_BUTTON : PipeConfigMenu.PRIORITY_DOWN_BUTTON);
        }
    }

    /** Sets a control's hover text, only when it changed. */
    private void name(AbstractWidget widget, Component name) {
        if (!name.equals(named.put(widget, name))) {
            widget.setTooltip(Tooltip.create(name));
        }
    }

    /** The side window's controls follow what the server says is installed. */
    @Override
    protected void updateWidgets() {
        if (filterMode != null) {
            filterMode.visible = menu.hasFilter();
            for (int i = 0; i < filterSlots.size(); i++) {
                filterSlots.get(i).visible = menu.hasFilter();
                ItemStack stack = menu.filterStack(i);
                name(filterSlots.get(i), stack.isEmpty() ? Component.translatable(KEY + "filter_slot") : stack.getHoverName());
            }
        }
        if (priority != null) {
            priority.visible = menu.hasPriority();
            name(priority, Component.translatable(KEY + "priority", menu.priority()));
            priority.setY(panelTop() + layout.priorityStepper(menu.hasFilter()).y());
        }
    }

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        PipeConfigLayout.Rect side = layout.sidePanel(menu.hasFilter(), menu.hasPriority());
        if (side != null) {
            Panels.panel(canvas, panelLeft() + side.x(), panelTop() + side.y(), side.width(), side.height());
        }
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        super.drawLabels(canvas, mouseX, mouseY);
        PipeConfigLayout.Rect row = layout.rateRow();
        canvas.glyphIn(pipeGlyph(menu.pipe()), row.x(), row.y() - 2, 12, 12, 0xFF000000 | menu.pipe().color());
        canvas.text(menu.rate().text(), row.x() + 15, row.y(), canvas.color(Color.TEXT));
        Component side = menu.faceName();
        canvas.text(side, row.x() + row.width() - canvas.textWidth(side), row.y(), canvas.color(Color.TEXT_MUTED));
    }

    private static Glyph pipeGlyph(PipeType pipe) {
        return Glyph.named(pipe == PipeType.ITEM ? "items" : pipe.id());
    }
}
