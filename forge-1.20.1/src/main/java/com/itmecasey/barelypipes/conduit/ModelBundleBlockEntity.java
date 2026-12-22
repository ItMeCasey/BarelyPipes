package com.itmecasey.barelypipes.conduit;

import com.itmecasey.barelypipes.client.model.BundleModelData;
import com.itmecasey.barelypipes.compat.ae2.Ae2Compat;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

/**
 * The part of the bundle's block entity that hands its contents to the block model.
 * core-bypass: Barely Core has no model data, so the loader's own is used here and in the model.
 */
abstract class ModelBundleBlockEntity extends BlockEntity {
    ModelBundleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    abstract BundleState bundle();

    abstract Object meLink();

    /** The block entity is in a loaded chunk. */
    protected abstract void loaded();

    /** The client got new contents from the server. */
    protected abstract void contentsArrived();

    /** Asks for fresh model data; only does anything on the client. */
    protected final void refreshModel() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        loaded();
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        super.onDataPacket(connection, packet);
        contentsArrived();
    }

    @Override
    public ModelData getModelData() {
        // A copy, because the chunk mesher reads this on its own thread.
        return ModelData.builder().with(BundleModelData.BUNDLE, bundle().copy()).build();
    }

    /** AE2 on this version finds the ME pipe's grid node by asking the block entity. */
    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        LazyOptional<T> node = Ae2Compat.gridNode(capability, meLink());
        return node.isPresent() ? node : super.getCapability(capability, side);
    }
}
