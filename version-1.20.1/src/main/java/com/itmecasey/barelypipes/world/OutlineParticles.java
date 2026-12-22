package com.itmecasey.barelypipes.world;

import com.itmecasey.barelypipes.core.configurator.ConfigArea;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3f;

/**
 * Outlines the blocks of a pipe network in colored dust for the player who looks at it with the Pipe
 * Tool. The server sends the particles straight to that player, so nobody else sees them and no
 * client code is needed. Dust fades quickly, so the outline is sent again while it should last.
 */
public final class OutlineParticles {
    /** The most blocks one outline covers, nearest first, so a huge network cannot flood a player's connection. */
    public static final int MAX_BLOCKS = 48;
    private static final int COLOR = 0xFFB347;

    private OutlineParticles() {
    }

    /** Shows the outline once. */
    public static void show(ServerPlayer player, ServerLevel level, List<BlockPos> blocks) {
        List<BlockPos> nearest = new ArrayList<>(blocks);
        nearest.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(player.blockPosition())));
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(((COLOR >> 16) & 0xFF) / 255.0F, ((COLOR >> 8) & 0xFF) / 255.0F, (COLOR & 0xFF) / 255.0F), 0.6F);
        for (ConfigArea.Point point : corners(nearest.subList(0, Math.min(MAX_BLOCKS, nearest.size())))) {
            level.sendParticles(player, dust, true,
                    point.x(), point.y(), point.z(), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The corners of the blocks, without repeats: neighbors share the corners between them. */
    public static List<ConfigArea.Point> corners(List<BlockPos> blocks) {
        Set<ConfigArea.Point> points = new LinkedHashSet<>();
        for (BlockPos pos : blocks) {
            points.addAll(ConfigArea.outline(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0, 1.0));
        }
        return new ArrayList<>(points);
    }
}
