package com.itmecasey.barelypipes.conduit;

import com.itmecasey.barelycore.api.look.BlockLook;
import com.itmecasey.barelycore.api.look.LookBlockEntity;
import com.itmecasey.barelycore.api.pipe.NetworkPipe;
import com.itmecasey.barelycore.api.pipe.PipeBox;
import com.itmecasey.barelycore.api.pipe.PipeNetworks;
import com.itmecasey.barelycore.api.pipe.SidePartHost;
import com.itmecasey.barelycore.api.pipe.SidePartType;
import com.itmecasey.barelycore.api.pipe.SideParts;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import com.itmecasey.barelypipes.BarelyPipesConfig;
import com.itmecasey.barelypipes.compat.ae2.Ae2Compat;
import com.itmecasey.barelypipes.conduit.transfer.PipeFluidInlet;
import com.itmecasey.barelypipes.conduit.transfer.TransferEngine;
import com.itmecasey.barelypipes.conduit.transfer.TransferNetworks;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import com.itmecasey.barelypipes.core.conduit.ConduitLayout;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeFlow;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.save.SaveSchema;
import com.itmecasey.barelypipes.registry.ModBlockEntities;
import com.itmecasey.barelypipes.save.SaveVersion;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Remembers what is inside a {@link ConduitBundleBlock}: the pipes, their connections and their
 * modes. The data itself lives in a {@link BundleState}; this class saves it, sends it to
 * clients and keeps it up to date with the neighbors. On the server it also ticks, handing the
 * bundle's share of the transfer work to {@link TransferEngine}.
 *
 * <p>Next to a storage pipe it can also hold side parts, such as Barely Storage's buses and terminals, one on each side. The
 * storage pipe carries that mod's network from one side to the next.
 */
public class ConduitBundleBlockEntity extends LookBlockEntity implements SidePartHost {
    private static final String TAG_BUNDLE = "bundle";
    private static final String TAG_REDSTONE = "redstone";
    /** What moves through the pipes, for clients only; never in a save. */
    private static final String TAG_FLOW = "flow";
    /** The Filter and Priority upgrades at single faces. Missing in saves from before they existed. */
    private static final String TAG_ENDPOINTS = "endpoints";
    /** The parts on the sides, and what clients get of them. */
    private static final String TAG_PARTS = "parts";
    private static final String TAG_PART_LOOKS = "part_looks";

    /** How often an ME pipe looks whether its network has power, in ticks. */
    private static final int ME_CHECK_TICKS = 20;

    private BundleState bundle = new BundleState();
    private EndpointSettings endpoints = new EndpointSettings();
    /** The redstone level this bundle outputs at each face (indexed like {@link Face}); 0 where it exports nothing. */
    private final int[] redstoneOutput = new int[6];
    /** The fluid inlets handed out to other mods, one slot per side; see {@link #fluidInlet}. */
    private final PipeFluidInlet[] inlets = new PipeFluidInlet[6];
    /** The AE2 grid node of the ME pipe, when AE2 is installed and there is one; see {@link Ae2Compat}. */
    private @Nullable Object meLink;
    private final SideParts parts = new SideParts(this);
    /** The outline with the parts in it, or {@code null} when it has to be worked out again. */
    private @Nullable VoxelShape shape;
    private boolean started;

    /** Call once while the mod is being constructed. A fluid pipe's Open and Import faces take fluid from other mods' pipes and pumps, and its parts offer their items. */
    public static void init() {
        BarelyCoreStorages.exposeFluidStorage(ModBlockEntities.CONDUIT_BUNDLE, ConduitBundleBlockEntity::fluidInlet);
        SideParts.exposeItems(ModBlockEntities.CONDUIT_BUNDLE);
    }

    public ConduitBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT_BUNDLE.get(), pos, state);
    }

    /** The bundle's data. Callers that change it must call {@link #changed()} afterwards. */
    public BundleState bundle() {
        return bundle;
    }

    /**
     * The Filter and Priority upgrades installed at single faces, and their settings. Callers
     * that change them must call {@link #changed()} afterwards, which also makes the transfer
     * engine pick the new settings up.
     */
    public EndpointSettings endpoints() {
        return endpoints;
    }

    /** Server tick: lets the transfer engine move things for the pipes in this bundle. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ConduitBundleBlockEntity entity) {
        if (level instanceof ServerLevel serverLevel && !entity.bundle.set().isEmpty()) {
            if (!entity.started) {
                entity.started = true;
                entity.syncMeLink();
                entity.parts.loaded();
                PipeNetworks.changed(NetworkPipe.STORAGE, level, pos);
            }
            entity.parts.tick(serverLevel);
            TransferEngine.tick(serverLevel, entity);
            if (entity.meLink != null && (serverLevel.getGameTime() + pos.asLong()) % ME_CHECK_TICKS == 0) {
                PipeType me = entity.bundle.set().contains(PipeType.DENSE_ME) ? PipeType.DENSE_ME : PipeType.ME;
                entity.showFlow(me, PipeFlow.pack(Ae2Compat.working(entity.meLink) ? PipeFlow.ON : PipeFlow.NONE));
            }
        }
    }

    /** Shows what moves through one of the pipes (packed by {@link PipeFlow}); clients are told only when it changes. */
    public void showFlow(PipeType type, int packed) {
        if (bundle.set().contains(type) && bundle.setFlow(type.lane(), packed) && level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Adds a lowest-tier pipe if its lane is free.
     *
     * @return false if the lane is already taken
     */
    public boolean addPipe(PipeType type) {
        return addPipe(type, Tier.IRON);
    }

    /**
     * Adds a pipe of the given tier if its lane is free.
     *
     * @return false if the lane is already taken
     */
    public boolean addPipe(PipeType type, Tier tier) {
        if (bundle.set().hasLaneFor(type)) {
            return false;
        }
        bundle.addPipe(type, tier);
        endpoints.clearLane(type.lane());
        refreshConnections();
        // Adding a pipe changes the bundle even when no connection changed, so always save and sync.
        changed();
        return true;
    }

    /** Looks at the neighbors again and updates the connections. Does nothing on the client. */
    public void refreshConnections() {
        if (level == null || level.isClientSide()) {
            return;
        }
        if (Connections.refresh(level, worldPosition, bundle)) {
            changed();
        }
    }

    /** The AE2 link of the ME pipe, or {@code null}; only {@link Ae2Compat} looks inside it. */
    public @Nullable Object meLink() {
        return meLink;
    }

    // --- Side parts and the storage network --------------------------------------------------

    @Override
    public SideParts parts() {
        return parts;
    }

    @Override
    public void partsChanged() {
        followParts();
        if (level != null && !level.isClientSide()) {
            Connections.refresh(level, worldPosition, bundle);
            changed();
        }
    }

    /** Tells the bundle's data which sides have a part. */
    private void followParts() {
        int mask = 0;
        for (Direction side : Direction.values()) {
            mask |= parts.occupied(side) ? 1 << side.get3DDataValue() : 0;
        }
        bundle.setParts(mask);
        shape = null;
    }

    /** A part can take over a side from a machine connection, but never cuts a pipe that goes on to the next block. */
    @Override
    public boolean takesPart(SidePartType type, Direction side) {
        if (!SidePartHost.super.takesPart(type, side)) {
            return false;
        }
        Face face = Face.byIndex(side.get3DDataValue());
        for (PipeType pipe : bundle.set().types()) {
            if (bundle.isConnected(pipe.lane(), face) && !bundle.isExternal(pipe.lane(), face)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean carries(Identifier network) {
        return NetworkPipe.STORAGE.equals(network) && bundle.set().contains(PipeType.STORAGE);
    }

    /**
     * The storage pipe carries the network to every pipe it joins, and to a machine of the network when that side is Open. A
     * side set to import or export stays what it always was: a one way door that moves items and joins nothing.
     */
    @Override
    public boolean joins(Identifier network, Direction side) {
        Face face = Face.byIndex(side.get3DDataValue());
        int lane = PipeType.STORAGE.lane();
        if (!carries(network) || bundle.hasPart(face)) {
            return false;
        }
        ConnectionMode mode = bundle.mode(lane, face);
        return bundle.isExternal(lane, face) ? mode == ConnectionMode.OPEN : mode != ConnectionMode.BLOCKED;
    }

    @Override
    public BlockLook look() {
        List<BlockLook.Piece> pieces = new ArrayList<>(new BundleSkin(bundle).pieces(ConduitLayout.shared(bundle)));
        pieces.addAll(parts.look());
        return new BlockLook(pieces);
    }

    /** The outline and collision: every pipe, connector and part as drawn. */
    VoxelShape shape() {
        if (parts.isEmpty()) {
            return BundleShapes.of(bundle);
        }
        if (shape == null) {
            VoxelShape all = BundleShapes.of(bundle);
            for (PipeBox box : parts.boxes()) {
                all = Shapes.or(all, Block.box(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
            }
            shape = all;
        }
        return shape;
    }

    /** The block is going for good: what is in its parts drops. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        parts.removeAll();
    }

    /** Keeps the ME pipe's AE2 node in step with the bundle, and tells AE2 when it comes or goes. */
    private void syncMeLink() {
        Object before = meLink;
        meLink = Ae2Compat.sync(this, meLink);
        if (meLink != before && level != null) {
            BarelyCoreStorages.changed(this);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock(), null);
        }
    }

    /** Saves, redraws on clients, and lets neighboring bundles recheck their connections. */
    public void changed() {
        setChanged();
        shape = null;
        if (level != null) {
            TransferNetworks.topologyChanged(level);
            if (!level.isClientSide()) {
                PipeNetworks.changed(NetworkPipe.STORAGE, level, worldPosition);
            }
            // Which faces take fluid from other mods' pipes follows the faces' modes.
            dropInlets();
            syncMeLink();
            clearStaleRedstone();
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
            level.updateNeighborsAt(worldPosition, state.getBlock(), null);
        }
    }

    /**
     * What other mods' pipes and pumps see at a face: a fluid pipe's Open and Import faces take fluid
     * from them (see {@link PipeFluidInlet}). The same view is handed out until the faces change.
     */
    public @Nullable PipeFluidInlet fluidInlet(@Nullable Direction side) {
        if (side == null) {
            return null;
        }
        int index = side.get3DDataValue();
        if (inlets[index] == null) {
            inlets[index] = PipeFluidInlet.forSide(this, side);
        }
        return inlets[index];
    }

    /** Forgets the inlets and tells other mods to look again. */
    private void dropInlets() {
        Arrays.fill(inlets, null);
        BarelyCoreStorages.changed(this);
    }

    /** Called when the block entity goes away (broken or unloaded); the transfer engine forgets this position. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        Ae2Compat.stop(meLink);
        meLink = null;
        if (level != null) {
            TransferNetworks.forget(level, worldPosition);
            if (!level.isClientSide()) {
                PipeNetworks.changed(NetworkPipe.STORAGE, level, worldPosition);
            }
        }
    }

    // --- Redstone output ---------------------------------------------------------------------

    /** Whether a redstone pipe in this bundle currently pushes a signal out through this face. */
    public boolean exportsRedstone(Face face) {
        int lane = PipeType.REDSTONE.lane();
        return bundle.set().contains(PipeType.REDSTONE)
                && bundle.isConnected(lane, face)
                && bundle.isExternal(lane, face)
                && bundle.mode(lane, face).pushesToNeighbor();
    }

    /** The redstone level this bundle outputs toward a neighbor on the given side; 0 if none. */
    public int redstoneOutput(Direction side) {
        Face face = Face.byIndex(side.get3DDataValue());
        return exportsRedstone(face) ? redstoneOutput[face.index()] : 0;
    }

    /**
     * Sets the output at one face. Neighbors are told only when the value really changes, so a
     * steady signal costs no block updates.
     */
    public void setRedstoneOutput(Face face, int value) {
        int next = exportsRedstone(face) ? value : 0;
        if (redstoneOutput[face.index()] == next) {
            return;
        }
        redstoneOutput[face.index()] = next;
        setChanged();
        if (level != null && !level.isClientSide()) {
            Direction side = Direction.from3DDataValue(face.index());
            BlockPos target = worldPosition.relative(side);
            Block block = getBlockState().getBlock();
            level.neighborChanged(target, block, null);
            // Strong power also reaches the neighbors of the block we power.
            level.updateNeighborsAtExceptFromFacing(target, block, side.getOpposite(), null);
        }
    }

    /** Zeroes outputs at faces that no longer export, for instance after the wrench switched one off. */
    private void clearStaleRedstone() {
        for (Face face : Face.values()) {
            if (redstoneOutput[face.index()] != 0 && !exportsRedstone(face)) {
                setRedstoneOutput(face, 0);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveBundle(output);
        if (!parts.isEmpty()) {
            parts.save(output.child(TAG_PARTS));
        }
    }

    private void saveBundle(ValueOutput output) {
        SaveVersion.stamp(output, SaveSchema.Kind.CONDUIT_BUNDLE);
        output.putIntArray(TAG_BUNDLE, bundle.serialize());
        output.putIntArray(TAG_REDSTONE, redstoneOutput);
        if (!endpoints.isEmpty()) {
            output.putString(TAG_ENDPOINTS, endpoints.encode());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // Version 1 has no parts and needs nothing else; reading it reports a save from a newer build.
        SaveVersion.read(SaveSchema.Kind.CONDUIT_BUNDLE, input);
        bundle = BundleState.deserialize(input.getIntArray(TAG_BUNDLE).orElse(null));
        endpoints = EndpointSettings.decode(input.getStringOr(TAG_ENDPOINTS, ""));
        endpoints.retainValid(bundle.set());
        // Only a client is ever sent these; a loaded save has none.
        bundle.setFlows(BarelyPipesConfig.animatePipes() ? input.getIntArray(TAG_FLOW).orElse(null) : null);
        int[] saved = input.getIntArray(TAG_REDSTONE).orElse(new int[0]);
        for (int i = 0; i < redstoneOutput.length; i++) {
            redstoneOutput[i] = i < saved.length ? saved[i] : 0;
        }
        input.child(TAG_PART_LOOKS).ifPresentOrElse(parts::loadLook, () -> parts.load(input.childOrEmpty(TAG_PARTS)));
        followParts();
        // Adding a pipe, joining a neighbor or attaching to a machine leaves the block state as it was, so on the client
        // nothing else tells the chunk renderer to rebuild.
        if (level != null && level.isClientSide()) {
            lookChanged();
        }
    }

    /** Clients get the pipes, what moves through them and how the parts look, but not what is in the parts. */
    @Override
    protected void saveForClients(ValueOutput output) {
        saveBundle(output);
        output.putIntArray(TAG_FLOW, bundle.flows());
        if (!parts.isEmpty()) {
            parts.saveLook(output.child(TAG_PART_LOOKS));
        }
    }
}
