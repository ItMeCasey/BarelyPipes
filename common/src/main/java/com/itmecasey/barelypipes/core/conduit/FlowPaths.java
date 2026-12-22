package com.itmecasey.barelypipes.core.conduit;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Works out which arms of a network something is moving through and which way: the shortest way
 * from every face that gives to a face that takes, and from a face that gives to every face that
 * takes. It knows nothing about blocks, so it can be tested on plain graphs.
 */
public final class FlowPaths {
    private FlowPaths() {
    }

    /** One face of one node where the network meets a machine. */
    public record End<N>(N node, Face face) {
    }

    /** How the search reached a node: from {@code from}, by leaving it through {@code face}. */
    private record Step<N>(N from, Face face) {
    }

    /**
     * Finds the arms in use.
     *
     * @param sources   the faces something comes in at
     * @param sinks     the faces it goes out at
     * @param neighbors the nodes joined to a node, by the face that joins them
     * @return the packed flow (see {@link PipeFlow}) of every node something passes through
     */
    public static <N> Map<N, Integer> trace(Collection<End<N>> sources, Collection<End<N>> sinks,
                                            Function<N, Map<Face, N>> neighbors) {
        Map<N, Integer> flows = new HashMap<>();
        if (sources.isEmpty() || sinks.isEmpty()) {
            return flows;
        }
        Map<N, Step<N>> fromSources = search(sources, neighbors);
        for (End<N> sink : sinks) {
            if (!fromSources.containsKey(sink.node())) {
                continue;
            }
            mark(flows, sink.node(), sink.face(), PipeFlow.OUT);
            walk(fromSources, sink.node(), flows, true);
        }
        Map<N, Step<N>> fromSinks = search(sinks, neighbors);
        for (End<N> source : sources) {
            if (!fromSinks.containsKey(source.node())) {
                continue;
            }
            mark(flows, source.node(), source.face(), PipeFlow.IN);
            walk(fromSinks, source.node(), flows, false);
        }
        return flows;
    }

    /** Every node within reach of the ends, with the step that reached it first; an end's own node has a {@code null} origin. */
    private static <N> Map<N, Step<N>> search(Collection<End<N>> ends, Function<N, Map<Face, N>> neighbors) {
        Map<N, Step<N>> steps = new HashMap<>();
        ArrayDeque<N> queue = new ArrayDeque<>();
        for (End<N> end : ends) {
            if (steps.putIfAbsent(end.node(), new Step<>(null, null)) == null) {
                queue.add(end.node());
            }
        }
        while (!queue.isEmpty()) {
            N node = queue.poll();
            neighbors.apply(node).forEach((face, next) -> {
                if (steps.putIfAbsent(next, new Step<>(node, face)) == null) {
                    queue.add(next);
                }
            });
        }
        return steps;
    }

    /** Follows the steps back from {@code node}, marking both arms of every joint; {@code forward} when things moved along the steps. */
    private static <N> void walk(Map<N, Step<N>> steps, N node, Map<N, Integer> flows, boolean forward) {
        N at = node;
        for (Step<N> step = steps.get(at); step.from() != null; step = steps.get(at)) {
            mark(flows, step.from(), step.face(), forward ? PipeFlow.OUT : PipeFlow.IN);
            mark(flows, at, step.face().opposite(), forward ? PipeFlow.IN : PipeFlow.OUT);
            at = step.from();
        }
    }

    /** Sets the flow of one arm unless an earlier way already runs through it. */
    private static <N> void mark(Map<N, Integer> flows, N node, Face face, PipeFlow flow) {
        int packed = flows.getOrDefault(node, 0);
        if (PipeFlow.at(packed, face) == PipeFlow.NONE) {
            flows.put(node, PipeFlow.with(packed, face, flow));
        }
    }
}
