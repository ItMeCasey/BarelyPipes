package com.itmecasey.barelypipes.core.conduit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.barelypipes.core.Tier;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class FlowPathsTest {
    /** A row of pipes 0 to 4 from west to east, with 10 south of 2 as a dead end. */
    private static final Function<Integer, Map<Face, Integer>> ROW = node -> {
        Map<Face, Integer> next = new EnumMap<>(Face.class);
        if (node == 10) {
            next.put(Face.NORTH, 2);
            return next;
        }
        if (node > 0) {
            next.put(Face.WEST, node - 1);
        }
        if (node < 4) {
            next.put(Face.EAST, node + 1);
        }
        if (node == 2) {
            next.put(Face.SOUTH, 10);
        }
        return next;
    };

    private static FlowPaths.End<Integer> end(int node, Face face) {
        return new FlowPaths.End<>(node, face);
    }

    @Test
    void theWholeWayFlowsAndDeadEndsDoNot() {
        Map<Integer, Integer> flows = FlowPaths.trace(List.of(end(0, Face.WEST)), List.of(end(4, Face.UP)), ROW);
        assertEquals(PipeFlow.IN, PipeFlow.at(flows.get(0), Face.WEST));
        for (int node = 0; node < 4; node++) {
            assertEquals(PipeFlow.OUT, PipeFlow.at(flows.get(node), Face.EAST));
            assertEquals(PipeFlow.IN, PipeFlow.at(flows.get(node + 1), Face.WEST));
        }
        assertEquals(PipeFlow.OUT, PipeFlow.at(flows.get(4), Face.UP));
        assertEquals(PipeFlow.NONE, PipeFlow.at(flows.get(2), Face.SOUTH));
        assertFalse(flows.containsKey(10));
    }

    @Test
    void everySourceFindsItsWay() {
        Map<Integer, Integer> flows = FlowPaths.trace(List.of(end(0, Face.WEST), end(4, Face.EAST)), List.of(end(1, Face.UP)), ROW);
        assertEquals(PipeFlow.OUT, PipeFlow.at(flows.get(0), Face.EAST));
        assertEquals(PipeFlow.IN, PipeFlow.at(flows.get(4), Face.EAST));
        assertEquals(PipeFlow.OUT, PipeFlow.at(flows.get(3), Face.WEST));
    }

    @Test
    void nothingMovesWithoutBothEnds() {
        assertTrue(FlowPaths.trace(List.of(end(0, Face.WEST)), List.of(), ROW).isEmpty());
    }

    @Test
    void theLookChangesButTheSaveDoesNot() {
        BundleState state = new BundleState();
        state.addPipe(PipeType.ITEM, Tier.GOLD);
        int lane = PipeType.ITEM.lane();
        state.setConnection(lane, Face.EAST, true, false);
        BundleState.ModelKey idle = state.modelKey();
        int[] saved = state.serialize();
        assertTrue(state.setFlow(lane, PipeFlow.with(0, Face.WEST, PipeFlow.IN)));
        assertEquals(idle, state.modelKey(), "an arm that is not there shows nothing");
        assertTrue(state.setFlow(lane, PipeFlow.with(0, Face.EAST, PipeFlow.OUT)));
        assertFalse(state.setFlow(lane, PipeFlow.with(0, Face.EAST, PipeFlow.OUT)));
        assertNotEquals(idle, state.modelKey());
        assertEquals(state.modelKey(), state.copy().modelKey(), "the model's copy knows");
        assertEquals(List.of(java.util.Arrays.stream(saved).boxed().toArray()), List.of(java.util.Arrays.stream(state.serialize()).boxed().toArray()));
        assertEquals(PipeFlow.NONE, BundleState.deserialize(saved).flow(lane, Face.EAST));
    }
}
