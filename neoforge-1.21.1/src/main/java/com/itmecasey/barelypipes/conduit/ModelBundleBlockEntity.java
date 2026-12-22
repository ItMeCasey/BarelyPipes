package com.itmecasey.barelypipes.conduit;

import com.itmecasey.barelypipes.client.model.BundleModelData;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The part of the bundle's block entity that hands its contents to the block model.
 * core-bypass: Barely Core has no model data, so the loader's own is used here and in the model.
 */
abstract class ModelBundleBlockEntity extends BlockEntity {
    ModelBundleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    abstract BundleState bundle();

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
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        contentsArrived();
    }

    @Override
    public ModelData getModelData() {
        // A copy, because the chunk mesher reads this on its own thread.
        return ModelData.builder().with(BundleModelData.BUNDLE, bundle().copy()).build();
    }
}
