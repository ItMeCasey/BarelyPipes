package com.itmecasey.barelypipes.core.conduit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.barelypipes.core.Tier;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToolTest {

    @Test
    void theToolCyclesThroughEveryModeAndWraps() {
        ToolMode mode = ToolMode.WRENCH;
        for (int i = 0; i < ToolMode.values().length; i++) {
            mode = mode.next();
        }
        assertEquals(ToolMode.WRENCH, mode);
    }

    @Test
    void oldConduitToolsKeepASensibleMode() {
        assertEquals(ToolMode.WRENCH, ToolMode.byName("edit"));
        assertEquals(ToolMode.SETTINGS, ToolMode.byName("paste"));
        for (ToolMode mode : ToolMode.values()) {
            assertEquals(mode, ToolMode.byName(mode.name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    // --- RunPlanner -------------------------------------------------------------------------

    @Test
    void aStraightRunIncludesBothEndsInOrder() {
        List<RunPlanner.Pos> run = RunPlanner.line(new RunPlanner.Pos(0, 5, 0), new RunPlanner.Pos(3, 5, 0));
        assertEquals(List.of(new RunPlanner.Pos(0, 5, 0), new RunPlanner.Pos(1, 5, 0),
                new RunPlanner.Pos(2, 5, 0), new RunPlanner.Pos(3, 5, 0)), run);
    }

    @Test
    void runsWorkInEveryDirection() {
        assertEquals(new RunPlanner.Pos(0, 2, 0), RunPlanner.line(new RunPlanner.Pos(0, 4, 0), new RunPlanner.Pos(0, 2, 0)).get(2));
        assertEquals(3, RunPlanner.line(new RunPlanner.Pos(0, 0, 0), new RunPlanner.Pos(0, 0, -2)).size());
    }

    @Test
    void oneBlockIsARunOfOne() {
        assertEquals(1, RunPlanner.line(new RunPlanner.Pos(7, 7, 7), new RunPlanner.Pos(7, 7, 7)).size());
    }

    @Test
    void positionsThatAreNotOnALineGiveNothing() {
        assertTrue(RunPlanner.line(new RunPlanner.Pos(0, 0, 0), new RunPlanner.Pos(1, 0, 1)).isEmpty());
        assertTrue(RunPlanner.line(new RunPlanner.Pos(0, 0, 0), new RunPlanner.Pos(1, 1, 1)).isEmpty());
    }

    @Test
    void overlongRunsAreRefused() {
        assertEquals(RunPlanner.MAX_LENGTH,
                RunPlanner.line(new RunPlanner.Pos(0, 0, 0), new RunPlanner.Pos(RunPlanner.MAX_LENGTH - 1, 0, 0)).size());
        assertTrue(RunPlanner.line(new RunPlanner.Pos(0, 0, 0), new RunPlanner.Pos(RunPlanner.MAX_LENGTH, 0, 0)).isEmpty());
    }

    // --- ConnectorSettings -------------------------------------------------------------------

    private static final int ITEM = PipeType.ITEM.lane();

    private static ConnectorSettings copied() {
        BundleState bundle = new BundleState();
        bundle.addPipe(PipeType.ITEM, Tier.GOLD);
        bundle.setMode(ITEM, Face.NORTH, ConnectionMode.EXPORT);
        bundle.setDistribution(ITEM, DistributionMode.RANDOM);
        EndpointSettings endpoints = new EndpointSettings();
        endpoints.install(ITEM, Face.NORTH, EndpointSettings.Upgrade.FILTER);
        endpoints.install(ITEM, Face.NORTH, EndpointSettings.Upgrade.PRIORITY);
        endpoints.filter(ITEM, Face.NORTH).setEntry(2, "minecraft:diamond");
        endpoints.filter(ITEM, Face.NORTH).setWhitelist(false);
        endpoints.setPriority(ITEM, Face.NORTH, 3);
        return ConnectorSettings.from(bundle, endpoints, PipeType.ITEM, Face.NORTH);
    }

    @Test
    void connectorSettingsSurviveTheTool() {
        assertEquals(copied(), ConnectorSettings.decode(copied().encode()));
        BundleState plain = new BundleState();
        plain.addPipe(PipeType.ENERGY);
        ConnectorSettings bare = ConnectorSettings.from(plain, new EndpointSettings(), PipeType.ENERGY, Face.UP);
        assertEquals(bare, ConnectorSettings.decode(bare.encode()));
        for (String broken : new String[] {null, "", "a;b", "ITEM;NOPE;RANDOM;true;-;-"}) {
            assertEquals(null, ConnectorSettings.decode(broken));
        }
    }

    @Test
    void settingsLandOnAnotherFace() {
        BundleState bundle = new BundleState();
        bundle.addPipe(PipeType.ITEM);
        EndpointSettings endpoints = new EndpointSettings();
        endpoints.install(ITEM, Face.EAST, EndpointSettings.Upgrade.FILTER);
        endpoints.install(ITEM, Face.EAST, EndpointSettings.Upgrade.PRIORITY);
        copied().applyTo(bundle, endpoints, Face.EAST);
        assertEquals(ConnectionMode.EXPORT, bundle.mode(ITEM, Face.EAST));
        assertEquals(ConnectionMode.OPEN, bundle.mode(ITEM, Face.NORTH), "only the clicked face");
        assertEquals(DistributionMode.RANDOM, bundle.distribution(ITEM));
        assertEquals("minecraft:diamond", endpoints.filter(ITEM, Face.EAST).entry(2));
        assertEquals(3, endpoints.priority(ITEM, Face.EAST));
        assertEquals(Tier.IRON, bundle.tier(ITEM), "tiers are not copied");
    }

    @Test
    void withoutTheUpgradesOnlyTheRestIsPasted() {
        BundleState bundle = new BundleState();
        bundle.addPipe(PipeType.ITEM);
        EndpointSettings endpoints = new EndpointSettings();
        copied().applyTo(bundle, endpoints, Face.EAST);
        assertTrue(endpoints.isEmpty());
        assertEquals(ConnectionMode.EXPORT, bundle.mode(ITEM, Face.EAST));
    }
}
