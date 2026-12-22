package com.itmecasey.barelypipes.conduit.transfer;

import com.itmecasey.barelycore.api.compat.BarelyCoreItemStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelycore.api.pipe.NetworkPipe;
import com.itmecasey.barelycore.api.pipe.PipeNetworks;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.PriorityPlanner;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Moves items for the storage pipe. It works like {@link ItemMover}, with one difference: a face
 * can end at a Barely Storage machine as well as at an ordinary inventory. A network face
 * gives any item the network holds (the filter picks which) and takes whatever the racks have room
 * for; an inventory face behaves as it does for the item pipe.
 *
 * <p>The pipe can also be part of a network itself, through a side part, a Storage Pipe or an Open side at a machine of the
 * network. Then an inventory face that only imports gives to that network and one that only exports takes from it. An Open
 * inventory face leaves it alone, since items would only go around in circles.
 *
 * <p>All of them are handled through {@link Port}, so one loop serves every combination:
 * inventory to network, network to inventory, and one network to another through two different faces.
 */
final class StorageMover implements ResourceMover {
    /** A place items can leave from or arrive at. */
    interface Port {
        /** The face it is at, or {@code null} for the network the pipe is part of. */
        @Nullable NetworkEndpoint endpoint();

        /** Whether an item may pass, by its id. */
        default boolean allows(String item) {
            return endpoint() == null || endpoint().allows(item);
        }

        default int priority() {
            return endpoint() == null ? PriorityPlanner.DEFAULT : endpoint().priority();
        }

        /** The stack this port would hand out next (at most {@code batch} items, filter applied), or empty. Changes nothing. */
        ItemStack peek(int batch);

        /** Takes {@code wanted} out for real; returns what actually came out. */
        ItemStack take(ItemStack wanted);

        /** How many of the stack this port accepts; with {@code simulate} nothing changes. */
        int accept(ItemStack stack, boolean simulate);
    }

    @Override
    public void run(ServerLevel level, LaneNetwork network, LaneState state) {
        if (!state.cooldownElapsed(network.ticksPerOperation())) {
            return;
        }
        List<Port> sources = new ArrayList<>();
        List<Port> sinks = new ArrayList<>();
        for (NetworkEndpoint endpoint : network.endpoints()) {
            if (!level.isLoaded(endpoint.target())) {
                continue;
            }
            Port port = portFor(level, endpoint);
            if (port == null) {
                continue;
            }
            if (endpoint.pulls()) {
                sources.add(port);
            }
            if (endpoint.pushes()) {
                sinks.add(port);
            }
        }
        PipeNetworks.Items own = network.endpoints().isEmpty() ? null
                : PipeNetworks.items(NetworkPipe.STORAGE, level, network.leader());
        if (own != null && own.online()) {
            Port port = new NetworkPort(null, own);
            sources.add(port);
            sinks.add(port);
        }
        if (sources.isEmpty() || sinks.isEmpty()) {
            return;
        }
        int start = Math.floorMod(state.nextRotation(), sources.size());
        for (int step = 0; step < sources.size(); step++) {
            Port source = sources.get((start + step) % sources.size());
            try {
                moveBatch(level, network, source, sinks, state);
            } catch (RuntimeException e) {
                TransferFaults.report(at(source, network), e);
            }
        }
    }

    private static Port portFor(ServerLevel level, NetworkEndpoint endpoint) {
        if (PipeNetworks.joins(NetworkPipe.STORAGE, level, endpoint.target(), endpoint.machineSide())) {
            PipeNetworks.Items items = PipeNetworks.items(NetworkPipe.STORAGE, level, endpoint.target());
            return items == null ? null : new NetworkPort(endpoint, items);
        }
        BarelyCoreItemStorage handler = BarelyCoreTransfers.items(level, endpoint.target(), endpoint.machineSide());
        return handler == null ? null : new HandlerPort(endpoint, handler);
    }

    private static BlockPos at(Port port, LaneNetwork network) {
        return port.endpoint() == null ? network.leader() : port.endpoint().target();
    }

    private static void moveBatch(ServerLevel level, LaneNetwork network, Port source, List<Port> sinks, LaneState state) {
        ItemStack offer = source.peek(network.itemsPerOperation());
        if (offer.isEmpty()) {
            return;
        }
        String id = BuiltInRegistries.ITEM.getKey(offer.getItem()).toString();
        int[] priorities = new int[sinks.size()];
        for (int j = 0; j < priorities.length; j++) {
            priorities[j] = sinks.get(j).priority();
        }
        int[] order = PriorityPlanner.byPriority(
                (source.endpoint() == null ? network.endpoints().get(0) : source.endpoint()).distribution().order(sinks.size(), state.rotation(), state.random()), priorities);
        boolean anyone = false;
        for (int index : order) {
            Port sink = sinks.get(index);
            if (!same(source, sink) && sink.allows(id) && sink.accept(offer, true) > 0) {
                anyone = true;
                break;
            }
        }
        if (!anyone) {
            return;
        }
        ItemStack taken = source.take(offer);
        int remaining = taken.getCount();
        for (int index : order) {
            if (remaining <= 0) {
                break;
            }
            Port sink = sinks.get(index);
            if (same(source, sink) || !sink.allows(id)) {
                continue;
            }
            try {
                ItemStack part = taken.copyWithCount(remaining);
                if (sink.accept(part, true) > 0) {
                    remaining -= sink.accept(part, false);
                }
            } catch (RuntimeException e) {
                TransferFaults.report(at(sink, network), e);
            }
        }
        if (remaining < taken.getCount()) {
            state.worked();
        }
        if (remaining > 0) {
            // Nobody took the rest after all: give it back, and drop it as a last resort so nothing vanishes.
            ItemStack rest = taken.copyWithCount(remaining);
            remaining -= source.accept(rest, false);
            if (remaining > 0) {
                Block.popResource(level, at(source, network), taken.copyWithCount(remaining));
            }
        }
    }

    /** Whether nothing should move between two ports: they are the same place, or an Open inventory and the pipe's own network. */
    private static boolean same(Port a, Port b) {
        if (a instanceof NetworkPort one && b instanceof NetworkPort two) {
            return one.items().same(two.items());
        }
        if (a.endpoint() == null || b.endpoint() == null) {
            NetworkEndpoint face = a.endpoint() == null ? b.endpoint() : a.endpoint();
            return face == null || face.mode() == ConnectionMode.OPEN;
        }
        return a.endpoint().target().equals(b.endpoint().target());
    }

    /** A whole Barely Storage network as one big inventory. */
    private record NetworkPort(@Nullable NetworkEndpoint endpoint, PipeNetworks.Items items) implements Port {
        @Override
        public ItemStack peek(int batch) {
            return items.online() ? items.peek(id -> allows(id.toString()), batch) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack take(ItemStack wanted) {
            return items.extract(wanted);
        }

        @Override
        public int accept(ItemStack stack, boolean simulate) {
            return !items.online() || stack.isEmpty() ? 0 : stack.getCount() - items.insert(stack, simulate).getCount();
        }
    }

    /** An ordinary inventory face. */
    private record HandlerPort(NetworkEndpoint endpoint, BarelyCoreItemStorage handler) implements Port {
        @Override
        public ItemStack peek(int batch) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemStack offered = handler.extract(slot, batch, true);
                if (!offered.isEmpty() && endpoint.allows(BuiltInRegistries.ITEM.getKey(offered.getItem()).toString())) {
                    return offered;
                }
            }
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack take(ItemStack wanted) {
            ItemStack taken = ItemStack.EMPTY;
            for (int slot = 0; slot < handler.size() && taken.getCount() < wanted.getCount(); slot++) {
                ItemStack inSlot = handler.getStack(slot);
                if (inSlot.isEmpty() || !ItemStack.isSameItemSameComponents(inSlot, wanted)) {
                    continue;
                }
                ItemStack part = handler.extract(slot, wanted.getCount() - taken.getCount(), false);
                if (part.isEmpty()) {
                    continue;
                }
                if (taken.isEmpty()) {
                    taken = part;
                } else {
                    taken.grow(part.getCount());
                }
            }
            return taken;
        }

        @Override
        public int accept(ItemStack stack, boolean simulate) {
            return stack.getCount() - handler.insert(stack, simulate).getCount();
        }
    }
}
