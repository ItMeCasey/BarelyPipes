package com.itmecasey.barelypipes.dev;

import com.itmecasey.barelycore.api.pipe.NetworkPipe;
import com.itmecasey.barelycore.api.pipe.PipeNetworks;
import com.itmecasey.barelycore.api.pipe.SidePart;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.conduit.tool.PipeToolActions;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.registry.ModBlocks;
import com.itmecasey.barelystorage.ItemKey;
import com.itmecasey.barelystorage.Keys;
import com.itmecasey.barelystorage.ModContent;
import com.itmecasey.barelystorage.StorageNetwork;
import com.itmecasey.barelystorage.block.RackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The storage pipe against a real Barely Storage network: a powered rack with a drive, a bundle with a storage pipe next to
 * it, and a chest on the pipe's far side. Items must go chest to network, and then network to chest when the faces are
 * swapped. A second line has a Storage Pipe of Barely Storage, bundles that carry the network, and parts on their sides.
 * Runs only when Barely Storage is installed.
 */
final class StorageSelfTest {
    private static final int PHASE_TICKS = 80;
    private static ServerLevel level;
    private static BlockPos rack;
    private static BlockPos bundle;
    private static BlockPos chest;
    private static BlockPos rack2;
    private static ConduitBundleBlockEntity host;
    private static int tick;
    private static boolean finished = true;

    private StorageSelfTest() {
    }

    static boolean present() {
        return PipeNetworks.provided(NetworkPipe.STORAGE);
    }

    static boolean finished() {
        return finished;
    }

    static void setUp(ServerLevel serverLevel) {
        if (!present()) {
            SelfTest.check("storage: BarelyStorage is present in the dev run", false);
            return;
        }
        level = serverLevel;
        finished = false;
        tick = 0;
        rack = new BlockPos(8, 300, 12);
        bundle = rack.east();
        chest = rack.east(2);
        for (BlockPos p : BlockPos.betweenClosed(rack.offset(-1, -1, -1), rack.offset(4, 1, 1))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(rack, ModContent.blocks().get("server_rack").defaultBlockState(), Block.UPDATE_ALL);
        RackBlockEntity rackEntity = (RackBlockEntity) level.getBlockEntity(rack);
        rackEntity.drives.setItem(0, new ItemStack(ModContent.item("cartridge_iron")));
        rackEntity.setEnergy(rackEntity.maxEnergy());
        level.setBlock(bundle, ModBlocks.CONDUIT_BUNDLE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        ConduitBundleBlockEntity entity = (ConduitBundleBlockEntity) level.getBlockEntity(bundle);
        entity.addPipe(PipeType.STORAGE);
        entity.refreshConnections();
        int lane = PipeType.STORAGE.lane();
        SelfTest.check("storage: the storage pipe attaches to a rack", entity.bundle().isConnected(lane, Face.WEST)
                && entity.bundle().isExternal(lane, Face.WEST));
        SelfTest.check("storage: the storage pipe attaches to a chest", entity.bundle().isConnected(lane, Face.EAST));
        // Phase 1: the chest gives, the network takes.
        entity.bundle().setMode(lane, Face.EAST, ConnectionMode.IMPORT);
        entity.bundle().setMode(lane, Face.WEST, ConnectionMode.EXPORT);
        entity.changed();
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        SelfTest.check("storage: a side that only exports does not join the network", !entity.joins(NetworkPipe.STORAGE, Direction.WEST));
        setUpParts();
        SelfTest.check("storage: only one of the two pipes has a recipe", !recipe("barelystorage", ModContent.PIPE) && recipe("barelypipes", "storage_pipe"));
        SelfTest.check("storage: Barely Storage's pipe crafts into ours", recipe("barelystorage", "barely_pipes_storage_pipe"));
    }

    private static boolean recipe(String mod, String name) {
        return level.getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(mod, name))).isPresent();
    }

    /** Rack, Storage Pipe, two bundles; an Import Bus at a chest and an Interface on the last bundle. */
    private static void setUpParts() {
        rack2 = new BlockPos(8, 300, 4);
        for (BlockPos p : BlockPos.betweenClosed(rack2.offset(-1, -1, -1), rack2.offset(4, 1, 2))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(rack2, ModContent.blocks().get("server_rack").defaultBlockState(), Block.UPDATE_ALL);
        RackBlockEntity rackEntity = (RackBlockEntity) level.getBlockEntity(rack2);
        rackEntity.drives.setItem(0, new ItemStack(ModContent.item("cartridge_iron")));
        rackEntity.setEnergy(rackEntity.maxEnergy());
        level.setBlock(rack2.east(), ModContent.blocks().get(ModContent.PIPE).defaultBlockState(), Block.UPDATE_ALL);
        ConduitBundleBlockEntity near = bundle(rack2.east(2));
        host = bundle(rack2.east(3));
        near.addPipe(PipeType.STORAGE);
        near.addPipe(PipeType.ITEM);
        host.addPipe(PipeType.STORAGE);
        host.addPipe(PipeType.ITEM);
        int lane = PipeType.STORAGE.lane();
        SelfTest.check("storage: a bundle joins Barely Storage's own pipe without a plate", near.bundle().isConnected(lane, Face.WEST)
                && !near.bundle().isExternal(lane, Face.WEST));
        SelfTest.check("storage: that pipe has an arm toward the bundle",
                level.getBlockEntity(rack2.east()) instanceof NetworkPipe pipe && pipe.joins(NetworkPipe.STORAGE, Direction.EAST));
        BlockPos source = rack2.east(3).south();
        level.setBlock(source, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        host.refreshConnections();
        int item = PipeType.ITEM.lane();
        host.bundle().setMode(item, Face.SOUTH, ConnectionMode.OFF);
        SelfTest.check("storage: before the part, the item pipe is at the chest", host.bundle().isConnected(item, Face.SOUTH));
        SelfTest.check("storage: a part cannot cut a pipe that goes on", !host.takesPart(ModContent.part("import_node"), Direction.WEST));
        SelfTest.check("storage: a part can take a machine's side", host.takesPart(ModContent.part("import_node"), Direction.SOUTH));
        host.parts().add(Direction.SOUTH, ModContent.part("import_node").create());
        host.parts().add(Direction.UP, ModContent.part("interface_node").create());
        host.parts().add(Direction.EAST, ModContent.part("storage_terminal").create());
        SelfTest.check("storage: the part took the side from the item pipe", !host.bundle().isConnected(item, Face.SOUTH));
        ((Container) level.getBlockEntity(source)).setItem(0, new ItemStack(Items.DIRT, 64));
    }

    private static ConduitBundleBlockEntity bundle(BlockPos pos) {
        level.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get().defaultBlockState(), Block.UPDATE_ALL);
        return (ConduitBundleBlockEntity) level.getBlockEntity(pos);
    }

    private static void checkParts() {
        StorageNetwork network = StorageNetwork.find(level, rack2);
        SelfTest.check("storage: bundles carry the network to their parts", network.imports.size() == 1 && network.interfaces.size() == 1);
        SelfTest.check("storage: an Import Bus on a bundle fills the network",
                network.pool().count(Keys.of(new ItemStack(Items.DIRT), level.registryAccess())) > 0);
        SelfTest.check("storage: the parts are in the outline", level.getBlockState(host.getBlockPos())
                .getShape(level, host.getBlockPos()).max(Direction.Axis.Y) > 0.99);
        // Saved and loaded again, everything is where it was.
        ConduitBundleBlockEntity copy = new ConduitBundleBlockEntity(host.getBlockPos(), host.getBlockState());
        copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                level.registryAccess(), host.saveWithFullMetadata(level.registryAccess())));
        SelfTest.check("storage: parts survive saving and loading", copy.parts().all().size() == 3
                && copy.parts().get(Direction.SOUTH).type() == ModContent.part("import_node") && copy.bundle().hasPart(Face.UP));
        SidePart up = host.parts().get(Direction.UP);
        SelfTest.check("storage: the wrench takes off one part and hands it back",
                PipeToolActions.removePart(host, up).items().get(0).is(up.type().item()) && host.parts().all().size() == 2);
        var given = PipeToolActions.remove(level, host.getBlockPos(), host, PipeType.STORAGE).items();
        SelfTest.check("storage: taking the storage pipe out hands back its parts", given.size() == 3 && host.parts().isEmpty()
                && host.bundle().set().contains(PipeType.ITEM));
        SelfTest.check("storage: the network ends where the pipe does", StorageNetwork.find(level, rack2).imports.isEmpty());
        SelfTest.check("storage: the item pipe has its side back", host.bundle().isConnected(PipeType.ITEM.lane(), Face.SOUTH));
    }

    static void tick() {
        if (finished) {
            return;
        }
        tick++;
        if (tick == PHASE_TICKS) {
            StorageNetwork network = StorageNetwork.find(level, rack);
            ItemKey cobble = Keys.of(new ItemStack(Items.COBBLESTONE), level.registryAccess());
            long stored = network.pool().count(cobble);
            SelfTest.check("storage: the network is online", network.online());
            SelfTest.check("storage: items from a chest go into the network through the pipe", stored > 0);
            SelfTest.check("storage: the chest shrank by what the network took",
                    ((Container) level.getBlockEntity(chest)).getItem(0).getCount() == 64 - stored);
            // Phase 2: swap the faces, the network gives and the chest takes.
            ConduitBundleBlockEntity entity = (ConduitBundleBlockEntity) level.getBlockEntity(bundle);
            int lane = PipeType.STORAGE.lane();
            entity.bundle().setMode(lane, Face.EAST, ConnectionMode.EXPORT);
            entity.bundle().setMode(lane, Face.WEST, ConnectionMode.IMPORT);
            entity.changed();
            ((Container) level.getBlockEntity(chest)).setItem(0, ItemStack.EMPTY);
        }
        if (tick == 2 * PHASE_TICKS) {
            Container inventory = (Container) level.getBlockEntity(chest);
            int in = 0;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                in += inventory.getItem(slot).getCount();
            }
            SelfTest.check("storage: items from the network come out into a chest through the pipe", in > 0);
            checkParts();
            finished = true;
        }
    }
}
