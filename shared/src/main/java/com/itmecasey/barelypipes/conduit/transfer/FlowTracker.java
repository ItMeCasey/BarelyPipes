package com.itmecasey.barelypipes.conduit.transfer;

import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.FlowPaths;
import com.itmecasey.barelypipes.core.conduit.PipeFlow;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Remembers which ends of a network something moved through lately, and shows it on the pipes. An
 * end stays in use a little longer than the pause between two moves, so a pipe that works steadily
 * looks steady; clients only hear about it when the look really changes.
 */
final class FlowTracker {
    /** The least time an end counts as in use after something moved, in ticks. */
    static final int HOLD = 40;

    private final Map<FlowPaths.End<BlockPos>, Long> sources = new HashMap<>();
    private final Map<FlowPaths.End<BlockPos>, Long> sinks = new HashMap<>();
    private long onUntil = Long.MIN_VALUE;
    /** What is on show now, so a tick without a change costs nothing. */
    private Set<FlowPaths.End<BlockPos>> shownSources = Set.of();
    private Set<FlowPaths.End<BlockPos>> shownSinks = Set.of();
    private boolean shownOn;
    private int shownVersion = -1;

    /** Something went in at {@code from} and out at {@code to}. */
    void moved(NetworkEndpoint from, NetworkEndpoint to, long until) {
        sources.put(new FlowPaths.End<>(from.bundle(), from.face()), until);
        sinks.put(new FlowPaths.End<>(to.bundle(), to.face()), until);
    }

    /** The whole network works, without a direction. */
    void on(long until) {
        onUntil = Math.max(onUntil, until);
    }

    /** Puts the current state on the network's pipes if it differs from what they show. */
    void show(ServerLevel level, LaneNetwork network, long now) {
        sources.values().removeIf(until -> until < now);
        sinks.values().removeIf(until -> until < now);
        boolean on = onUntil >= now;
        if (network.version() == shownVersion && on == shownOn && sources.keySet().equals(shownSources)
                && sinks.keySet().equals(shownSinks)) {
            return;
        }
        shownVersion = network.version();
        shownOn = on;
        shownSources = new HashSet<>(sources.keySet());
        shownSinks = new HashSet<>(sinks.keySet());

        int everywhere = PipeFlow.pack(on ? PipeFlow.ON : PipeFlow.NONE);
        Map<BlockPos, Integer> flows = on ? Map.of()
                : FlowPaths.trace(shownSources, shownSinks, node -> joined(level, network, node));
        for (BlockPos member : network.members()) {
            if (level.isLoaded(member) && level.getBlockEntity(member) instanceof ConduitBundleBlockEntity bundle) {
                bundle.showFlow(network.type(), flows.getOrDefault(member, everywhere));
            }
        }
    }

    private static Map<Face, BlockPos> joined(ServerLevel level, LaneNetwork network, BlockPos node) {
        return NetworkScanner.neighbors(level, node, network.type());
    }
}
