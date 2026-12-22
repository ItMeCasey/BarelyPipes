package com.itmecasey.barelypipes.core.conduit;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything set at one connector, as the Pipe Tool copies it: the pipe's connection mode and
 * distribution, and the settings of the Filter and Priority upgrades there. It is kept on the tool
 * as one short string.
 *
 * @param type      the kind of pipe; only the same kind takes the settings
 * @param whitelist whether the filter is a whitelist; meaningless without one
 * @param filter    the filter's slots, empty strings for empty ones, or {@code null} without a Filter upgrade
 * @param priority  the priority, or {@code null} without a Priority upgrade
 */
public record ConnectorSettings(PipeType type, ConnectionMode mode, DistributionMode distribution, boolean whitelist,
                                List<String> filter, Integer priority) {
    private static final String FIELD = ";";
    private static final String ENTRY = "|";
    private static final String NONE = "-";

    /** Reads the settings of a pipe at a face. */
    public static ConnectorSettings from(BundleState bundle, EndpointSettings endpoints, PipeType type, Face face) {
        int lane = type.lane();
        EndpointFilter filter = endpoints.filter(lane, face);
        List<String> entries = null;
        if (filter != null) {
            entries = new ArrayList<>();
            for (int slot = 0; slot < EndpointFilter.SLOTS; slot++) {
                entries.add(filter.entry(slot) == null ? "" : filter.entry(slot));
            }
        }
        return new ConnectorSettings(type, bundle.mode(lane, face), bundle.distribution(lane), filter != null && filter.isWhitelist(),
                entries, endpoints.has(lane, face, EndpointSettings.Upgrade.PRIORITY) ? endpoints.priority(lane, face) : null);
    }

    /** Whether the settings need this upgrade at the connector. */
    public boolean needs(EndpointSettings.Upgrade upgrade) {
        return upgrade == EndpointSettings.Upgrade.FILTER ? filter != null : priority != null;
    }

    /** Puts the settings on a pipe of the same kind; what needs an upgrade that is not installed is left out. */
    public void applyTo(BundleState bundle, EndpointSettings endpoints, Face face) {
        int lane = type.lane();
        bundle.setMode(lane, face, mode);
        bundle.setDistribution(lane, distribution);
        EndpointFilter target = endpoints.filter(lane, face);
        if (filter != null && target != null) {
            target.setWhitelist(whitelist);
            for (int slot = 0; slot < EndpointFilter.SLOTS; slot++) {
                String entry = slot < filter.size() ? filter.get(slot) : "";
                target.setEntry(slot, entry.isEmpty() ? null : entry);
            }
        }
        if (priority != null) {
            endpoints.setPriority(lane, face, priority);
        }
    }

    public String encode() {
        return String.join(FIELD, type.name(), mode.name(), distribution.name(), Boolean.toString(whitelist),
                priority == null ? NONE : priority.toString(), filter == null ? NONE : ENTRY + String.join(ENTRY, filter));
    }

    /** Reads {@link #encode()}'s string back; {@code null} when it is missing or damaged. */
    public static ConnectorSettings decode(String text) {
        String[] fields = text == null ? new String[0] : text.split(FIELD, -1);
        if (fields.length != 6) {
            return null;
        }
        try {
            List<String> filter = NONE.equals(fields[5]) ? null : List.of(fields[5].substring(1).split("\\" + ENTRY, -1));
            return new ConnectorSettings(PipeType.valueOf(fields[0]), ConnectionMode.valueOf(fields[1]),
                    DistributionMode.valueOf(fields[2]), Boolean.parseBoolean(fields[3]), filter,
                    NONE.equals(fields[4]) ? null : Integer.valueOf(fields[4]));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
