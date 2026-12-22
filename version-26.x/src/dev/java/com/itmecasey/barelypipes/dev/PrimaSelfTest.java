package com.itmecasey.barelypipes.dev;

import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Pipes against the machines of Prima Materia, when that mod is in the run's mods folder: every input, a result and a fluid. */
final class PrimaSelfTest {
    private static final int CHECK = 120;
    private static ServerLevel level;
    private static int tick;
    /** Machine id to the chest that feeds it and how many items that chest started with. */
    private static final Map<String, BlockPos> FEEDS = new LinkedHashMap<>();
    private static final Map<String, Integer> TAKES = new LinkedHashMap<>();
    private static BlockPos results;
    private static BlockPos fluidBarrel;

    private PrimaSelfTest() {
    }

    static boolean loaded() {
        return BuiltInRegistries.BLOCK.containsKey(id("sieve"));
    }

    static boolean finished() {
        return !loaded() || tick > CHECK;
    }

    static void setUp(ServerLevel serverLevel) {
        level = serverLevel;
        tick = 0;
    }

    static void tick() {
        tick++;
        if (tick == 5) {
            build();
        } else if (tick == CHECK) {
            FEEDS.forEach((machine, chest) -> {
                int left = count(chest);
                SelfTest.check("pipe feeds " + machine + " (took " + (64 - left) + ", at least " + TAKES.get(machine) + ")", 64 - left >= TAKES.get(machine));
            });
            SelfTest.check("pipe takes a finished result out of a barrel (" + count(results) + ")", count(results) == 2);
            Object amount = call(call(level.getBlockEntity(fluidBarrel), "state"), "amount");
            SelfTest.check("fluid pipe fills a barrel (" + amount + " mB)", Integer.valueOf(1000).equals(amount));
        }
    }

    private static void build() {
        feed("sieve", Items.GRAVEL, 1, 2);
        feed("crucible", Items.COBBLESTONE, 4, 4);
        feed("auto_hammer", Items.COBBLESTONE, 16, 6);
        feed("furnace_drive", Items.COAL, 32, 8);
        feed("wooden_barrel", Items.APPLE, 2, 10);
        Object sieve = call(level.getBlockEntity(new BlockPos(3, 300, 2)), "state");
        try {
            sieve.getClass().getMethod("setMesh", String.class, int.class, double.class).invoke(sieve, "primamateria:iron_mesh", 3, 1.25);
            BlockPos barrel = new BlockPos(1, 304, 2);
            level.setBlock(barrel, block("wooden_barrel"), Block.UPDATE_ALL);
            Object state = call(level.getBlockEntity(barrel), "state");
            state.getClass().getMethod("setResultAt", int.class, String.class, int.class).invoke(state, 0, "minecraft:diamond", 2);
        } catch (ReflectiveOperationException e) {
            SelfTest.check("Prima Materia's state is reachable: " + e, false);
        }
        results = new BlockPos(3, 304, 2);
        level.setBlock(results, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        pipe(new BlockPos(2, 304, 2), PipeType.ITEM);
        BlockPos tank = new BlockPos(1, 308, 2);
        fluidBarrel = new BlockPos(3, 308, 2);
        level.setBlock(tank, DevHooks.TEST_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        ((TestTankBlockEntity) level.getBlockEntity(tank)).tank().set(
                new com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
        level.setBlock(fluidBarrel, block("wooden_barrel"), Block.UPDATE_ALL);
        pipe(new BlockPos(2, 308, 2), PipeType.FLUID);
    }

    /** Chest, one pipe, machine. */
    private static void feed(String machine, Item item, int atLeast, int z) {
        BlockPos chest = new BlockPos(1, 300, z);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(item, 64));
        level.setBlock(chest.east(2), block(machine), Block.UPDATE_ALL);
        pipe(chest.east(), PipeType.ITEM);
        FEEDS.put(machine, chest);
        TAKES.put(machine, atLeast);
    }

    private static void pipe(BlockPos pos, PipeType type) {
        level.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get().defaultBlockState(), Block.UPDATE_ALL);
        ConduitBundleBlockEntity entity = (ConduitBundleBlockEntity) level.getBlockEntity(pos);
        entity.addPipe(type, Tier.DIAMOND);
        entity.bundle().setMode(type.lane(), Face.WEST, ConnectionMode.IMPORT);
        entity.bundle().setMode(type.lane(), Face.EAST, ConnectionMode.EXPORT);
        entity.refreshConnections();
        entity.changed();
    }

    private static net.minecraft.world.level.block.state.BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getValue(id(name)).defaultBlockState();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("primamateria", path);
    }

    private static Object call(Object target, String method) {
        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int count(BlockPos pos) {
        Container container = (Container) level.getBlockEntity(pos);
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            total += container.getItem(slot).getCount();
        }
        return total;
    }
}
