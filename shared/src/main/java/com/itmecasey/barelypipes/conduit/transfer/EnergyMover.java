package com.itmecasey.barelypipes.conduit.transfer;

import com.itmecasey.barelycore.api.compat.BarelyCoreEnergyStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelypipes.core.conduit.DistributionMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** Moves energy (FE) through an energy network, sharing it out the way {@link AmountMover} plans. */
final class EnergyMover implements ResourceMover {
    @Override
    public void run(ServerLevel level, LaneNetwork network, LaneState state) {
        long limit = Math.min(network.amountPerTick(), Integer.MAX_VALUE);

        List<AmountMover.Port> sources = new ArrayList<>();
        List<DistributionMode> modes = new ArrayList<>();
        List<AmountMover.Port> sinks = new ArrayList<>();
        for (NetworkEndpoint endpoint : network.endpoints()) {
            if (!level.isLoaded(endpoint.target())) {
                continue;
            }
            BarelyCoreEnergyStorage handler = BarelyCoreTransfers.energy(level, endpoint.target(), endpoint.machineSide());
            if (handler == null) {
                continue;
            }
            // The handler has no "can extract" flag; a machine that cannot give simply reports nothing available.
            EnergyPort port = new EnergyPort(endpoint, handler);
            if (endpoint.pulls()) {
                sources.add(port);
                modes.add(endpoint.distribution());
            }
            if (endpoint.pushes()) {
                sinks.add(port);
            }
        }
        state.moved("energy", AmountMover.move(sources, sinks, modes.toArray(new DistributionMode[0]), limit, state));
    }

    /** A machine's energy handler. Energy has one kind, so no filtering is needed; only priority applies. */
    private record EnergyPort(NetworkEndpoint endpoint, BarelyCoreEnergyStorage handler) implements AmountMover.Port {
        @Override
        public long available(long limit) {
            return handler.extract((int) limit, true);
        }

        @Override
        public long accepting(long limit) {
            return handler.insert((int) limit, true);
        }

        @Override
        public long extract(long amount) {
            return handler.extract((int) amount, false);
        }

        @Override
        public long insert(long amount) {
            return handler.insert((int) amount, false);
        }
    }
}
