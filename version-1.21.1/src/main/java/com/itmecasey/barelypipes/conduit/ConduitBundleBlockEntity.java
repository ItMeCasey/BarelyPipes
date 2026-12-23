package com.itmecasey.barelypipes.conduit;

import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import com.itmecasey.barelypipes.BarelyPipesConfig;
import com.itmecasey.barelypipes.compat.ae2.Ae2Compat;
import com.itmecasey.barelypipes.conduit.transfer.PipeFluidInlet;
import com.itmecasey.barelypipes.conduit.transfer.TransferEngine;
import com.itmecasey.barelypipes.conduit.transfer.TransferNetworks;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeFlow;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.save.SaveSchema;
import com.itmecasey.barelypipes.registry.ModBlockEntities;
import com.itmecasey.barelypipes.save.SaveVersion;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Remembers what is inside a {@link ConduitBundleBlock}: the pipes, their connections and their
 * modes. The data itself lives in a {@link BundleState}; this class saves it, sends it to
 * clients and keeps it up to date with the neighbors. On the server it also ticks, handing the
 * bundle's share of the transfer work to {@link TransferEngine}.
 */
public class ConduitBundleBlockEntity extends ModelBundleBlockEntity {
    private static final String TAG_BUNDLE = "bundle";
    private static final String TAG_REDSTONE = "redstone";
    /** What moves through the pipes, for clients only; never in a save. */
    private static final String TAG_FLOW = "flow";
    /** The Filter and Priority upgrades at single faces. Missing in saves from before they existed. */
    private static final String TAG_ENDPOINTS = "endpoints";

    /** How often an ME pipe looks whether its network has power, in ticks. */
    private static final int ME_CHECK_TICKS = 20;

    private BundleState bundle = new BundleState();
    private EndpointSettings endpoints = new EndpointSettings();
    /** The redstone level this bundle outputs at each face (indexed like {@link Face}); 0 where it exports nothing. */
    private final int[] redstoneOutput = new int[6];
    /** The fluid inlets handed out to other mods, one slot per side; see {@link #fluidInlet}. */
    private final PipeFluidInlet[] inlets = new PipeFluidInlet[6];
    /** The AE2 grid node of the ME pipe, when AE2 is installed and there is one; see {@link Ae2Compat}. */
    @Nullable
    private Object meLink;

    /** Call once while the mod is being constructed. A fluid pipe's Open and Import faces take fluid from other mods' pipes and pumps. */
    public static void init() {
        BarelyCoreStorages.exposeFluidStorage(ModBlockEntities.CONDUIT_BUNDLE, ConduitBundleBlockEntity::fluidInlet);
    }

    public ConduitBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT_BUNDLE.get(), pos, state);
    }

    /** The bundle's data. Callers that change it must call {@link #changed()} afterwards. */
    @Override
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
        if (level == null || level.isClientSide) {
            return;
        }
        if (Connections.refresh(level, worldPosition, bundle)) {
            changed();
        }
    }

    /** The AE2 link of the ME pipe, or {@code null}; only {@link Ae2Compat} looks inside it. */
    @Nullable
    public Object meLink() {
        return meLink;
    }

    @Override
    protected void loaded() {
        syncMeLink();
    }

    /** Keeps the ME pipe's AE2 node in step with the bundle, and tells AE2 when it comes or goes. */
    private void syncMeLink() {
        Object before = meLink;
        meLink = Ae2Compat.sync(this, meLink);
        if (meLink != before && level != null) {
            BarelyCoreStorages.changed(this);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** Saves, redraws on clients, and lets neighboring bundles recheck their connections. */
    public void changed() {
        setChanged();
        if (level != null) {
            TransferNetworks.topologyChanged(level);
            syncMeLink();
            clearStaleRedstone();
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
            level.updateNeighborsAt(worldPosition, state.getBlock());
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
        if (level != null && !level.isClientSide) {
            Direction side = Direction.from3DDataValue(face.index());
            BlockPos target = worldPosition.relative(side);
            Block block = getBlockState().getBlock();
            level.neighborChanged(target, block, worldPosition);
            // Strong power also reaches the neighbors of the block we power.
            level.updateNeighborsAtExceptFromFacing(target, block, side.getOpposite());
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        SaveVersion.stamp(tag, SaveSchema.Kind.CONDUIT_BUNDLE);
        tag.putIntArray(TAG_BUNDLE, bundle.serialize());
        tag.putIntArray(TAG_REDSTONE, redstoneOutput);
        if (!endpoints.isEmpty()) {
            tag.putString(TAG_ENDPOINTS, endpoints.encode());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Version 1 is the only layout so far; reading it reports a save from a newer build.
        SaveVersion.read(SaveSchema.Kind.CONDUIT_BUNDLE, tag);
        bundle = BundleState.deserialize(tag.getIntArray(TAG_BUNDLE));
        // Only a client is ever sent these; a loaded save has none.
        bundle.setFlows(BarelyPipesConfig.animatePipes() ? tag.getIntArray(TAG_FLOW) : null);
        int[] saved = tag.getIntArray(TAG_REDSTONE);
        for (int i = 0; i < redstoneOutput.length; i++) {
            redstoneOutput[i] = i < saved.length ? saved[i] : 0;
        }
        endpoints = EndpointSettings.decode(tag.getString(TAG_ENDPOINTS));
        endpoints.retainValid(bundle.set());
        // Only does anything on the client, where the chunk mesh has to pick up the new contents.
        refreshModel();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putIntArray(TAG_FLOW, bundle.flows());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Client side: new contents arrived from the server. Adding a pipe, joining a neighbor or
     * attaching to a machine leaves the block state as it was, so nothing else tells the chunk
     * renderer to rebuild; without this the new pipe or arm stays invisible until something else
     * nearby changes. {@link #loadAdditional} has already asked for fresh model data.
     */
    @Override
    protected void contentsArrived() {
        if (level != null && level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_IMMEDIATE);
        }
    }
}
