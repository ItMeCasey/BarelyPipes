package com.itmecasey.barelypipes.core.conduit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.barelypipes.core.Tier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PipeTexturesTest {
    /** The pipe textures as a build ships them; every build has the same set. */
    private static final Path TEXTURES = Path.of("..", "common", "src", "main", "resources",
            "assets", "barelypipes", "textures", "block");

    @Test
    void namesFollowTheArtsPattern() {
        assertEquals("pipe_fluid_arm_v_t1", PipeTextures.name(PipeType.FLUID, Tier.IRON, "arm_v"));
        assertEquals("pipe_fluid_arm_v_t2", PipeTextures.name(PipeType.FLUID, Tier.GOLD, "arm_v"));
        assertEquals("pipe_fluid_plug_t3", PipeTextures.name(PipeType.FLUID, Tier.DIAMOND, "plug"));
        assertEquals("pipe_storage_plug", PipeTextures.name(PipeType.STORAGE, Tier.DIAMOND, "plug"));
        assertEquals("pipe_redstone_arm_h", PipeTextures.name(PipeType.REDSTONE, Tier.GOLD, "arm_h"));
        assertEquals("pipe_dense_me_core_end", PipeTextures.name(PipeType.DENSE_ME, Tier.DIAMOND, "core_end"));
    }

    @Test
    void everyNameHasItsFileAndNothingIsLeftOver() throws Exception {
        List<String> names = PipeTextures.allNames();
        assertEquals(names.size(), new HashSet<>(names).size(), "duplicate names");
        List<String> files;
        try (Stream<Path> list = Files.list(TEXTURES)) {
            // Only the per-part textures: the folder also holds the item textures and pipe_node.
            files = list.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".png")).map(name -> name.replace(".png", ""))
                    .filter(name -> name.matches("pipe_.+_(arm|core|plug).*")).sorted().toList();
        }
        assertEquals(names.stream().sorted().toList(), files);
    }

    @Test
    void sidesFollowTheFaceTable() {
        // x: every side is H.
        for (Face face : List.of(Face.UP, Face.DOWN, Face.NORTH, Face.SOUTH)) {
            assertFalse(PipeTextures.vertical(0, face));
        }
        // y: every side is V.
        for (Face face : List.of(Face.NORTH, Face.SOUTH, Face.EAST, Face.WEST)) {
            assertTrue(PipeTextures.vertical(1, face));
        }
        // z: up and down are V, east and west H.
        assertTrue(PipeTextures.vertical(2, Face.UP));
        assertTrue(PipeTextures.vertical(2, Face.DOWN));
        assertFalse(PipeTextures.vertical(2, Face.EAST));
        assertFalse(PipeTextures.vertical(2, Face.WEST));
        assertTrue(PipeTextures.isEnd(2, Face.NORTH));
        assertFalse(PipeTextures.isEnd(2, Face.UP));
    }

    @Test
    void armsShowTheirShareOfTheTexture() {
        assertArrayEquals(new float[] {0, 0, 16, 8}, PipeTextures.armUv(true, 3.25));
        assertArrayEquals(new float[] {0, 0, 16, 16}, PipeTextures.armUv(false, 6.5));
        assertArrayEquals(new float[] {0, 0, 16, 16}, PipeTextures.armUv(false, 12), "never more than the whole texture");
    }

    private static String plug(Face plugFace, Face side, ConnectionMode mode) {
        return PipeTextures.plugSide(PipeType.ITEM, plugFace, side, mode);
    }

    @Test
    void plugChevronsPointTheWayThePipeGoes() {
        // A south plug (neighbor toward +z): on top the texture's top is toward -z, so an export (toward +z) points down in the texture.
        assertEquals("plug_down", plug(Face.SOUTH, Face.UP, ConnectionMode.EXPORT));
        assertEquals("plug_up", plug(Face.SOUTH, Face.UP, ConnectionMode.IMPORT));
        // Underneath the texture is turned the other way, so the same export points up.
        assertEquals("plug_up", plug(Face.SOUTH, Face.DOWN, ConnectionMode.EXPORT));
        // On the west side the texture's right edge is toward +z, so an export points right; on the east side left.
        assertEquals("plug_right", plug(Face.SOUTH, Face.WEST, ConnectionMode.EXPORT));
        assertEquals("plug_left", plug(Face.SOUTH, Face.EAST, ConnectionMode.EXPORT));
        // An up plug: every side's texture top is toward +y, so an export (up) points up.
        for (Face side : List.of(Face.NORTH, Face.SOUTH, Face.EAST, Face.WEST)) {
            assertEquals("plug_up", plug(Face.UP, side, ConnectionMode.EXPORT));
            assertEquals("plug_down", plug(Face.UP, side, ConnectionMode.IMPORT));
        }
        // An east plug seen from the south: the right edge is toward +x, so an export points right; from the north it is turned.
        assertEquals("plug_right", plug(Face.EAST, Face.SOUTH, ConnectionMode.EXPORT));
        assertEquals("plug_left", plug(Face.EAST, Face.NORTH, ConnectionMode.EXPORT));
        // Open shows both ways, along the height or the width; off shows the glyph alone and the plug's own end nothing.
        assertEquals("plug_both_v", plug(Face.SOUTH, Face.UP, ConnectionMode.OPEN));
        assertEquals("plug_both_h", plug(Face.SOUTH, Face.WEST, ConnectionMode.OPEN));
        assertEquals("plug", plug(Face.SOUTH, Face.UP, ConnectionMode.OFF));
        assertEquals(null, plug(Face.SOUTH, Face.NORTH, ConnectionMode.EXPORT));
        assertEquals("plug", PipeTextures.plugSide(PipeType.ME, Face.SOUTH, Face.UP, ConnectionMode.OPEN), "ME has no direction");
    }

    @Test
    void workingArmsShowWhereThingsGo() {
        assertEquals("arm_h", PipeTextures.armSide(PipeType.ITEM, Face.EAST, Face.SOUTH, PipeFlow.NONE));
        assertEquals("arm_h_right", PipeTextures.armSide(PipeType.ITEM, Face.EAST, Face.SOUTH, PipeFlow.OUT));
        assertEquals("arm_h_left", PipeTextures.armSide(PipeType.ITEM, Face.EAST, Face.SOUTH, PipeFlow.IN));
        // Straight through a block from west to east, both arms show the same way.
        assertEquals("arm_h_right", PipeTextures.armSide(PipeType.ITEM, Face.WEST, Face.SOUTH, PipeFlow.IN));
        assertEquals("arm_v_down", PipeTextures.armSide(PipeType.FLUID, Face.DOWN, Face.NORTH, PipeFlow.OUT));
        assertEquals("arm_v_on", PipeTextures.armSide(PipeType.STORAGE, Face.UP, Face.NORTH, PipeFlow.ON));
        List<String> names = PipeTextures.allNames();
        for (PipeType type : PipeType.values()) {
            for (Face arm : Face.values()) {
                for (Face side : Face.values()) {
                    if (side != arm && side != arm.opposite()) {
                        for (PipeFlow flow : PipeFlow.values()) {
                            assertTrue(names.contains(PipeTextures.name(type, Tier.GOLD, PipeTextures.armSide(type, arm, side, flow))));
                        }
                    }
                }
            }
        }
    }

    @Test
    void overlaysSkipThePartOfThePlugUnderThePlate() {
        // A south plug runs from z = 12 to the face at 16: its last pixel is under the two plate layers, so the overlay stops at 15.
        Box south = ConduitLayout.visiblePlug(new Box(6.5, 6.5, 12, 9.5, 9.5, 16), Face.SOUTH);
        assertEquals(12.0, south.minZ());
        assertEquals(15.0, south.maxZ());
        assertEquals(6.5, south.minX());
        // A north plug runs from the face at 0 to 4: the overlay starts at 1.
        assertEquals(1.0, ConduitLayout.visiblePlug(new Box(6.5, 6.5, 0, 9.5, 9.5, 4), Face.NORTH).minZ());
        assertEquals(15.0, ConduitLayout.visiblePlug(new Box(6.5, 12, 6.5, 9.5, 16, 9.5), Face.UP).maxY());
        assertEquals(1.0, ConduitLayout.visiblePlug(new Box(0, 6.5, 6.5, 4, 9.5, 9.5), Face.WEST).minX());
    }
}
