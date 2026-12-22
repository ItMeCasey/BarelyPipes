package com.itmecasey.barelypipes.conduit.transfer;

import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack;
import com.itmecasey.barelycore.api.compat.BarelyCoreFluidStorage;
import com.itmecasey.barelycore.api.compat.BarelyCoreTransfers;
import com.itmecasey.barelypipes.conduit.config.PipeConfigActions;
import com.itmecasey.barelypipes.core.conduit.DistributionMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/**
 * Moves fluid through a fluid network. A network carries one kind of fluid at a time: the first
 * source (in endpoint order) that holds any decides it, and only sources holding that fluid and
 * sinks that accept it take part in the step.
 *
 * <p>Filter upgrades narrow this down: a face whose filter rejects the fluid neither gives nor
 * takes it, and a fluid that no sink's filter would let in is passed over when choosing. Priority
 * upgrades decide which sinks fill first.
 */
final class FluidMover implements ResourceMover {
    @Override
    public void run(ServerLevel level, LaneNetwork network, LaneState state) {
        // Whatever other mods already pushed into the network this tick comes off the limit.
        long gameTime = level.getGameTime();
        int limit = (int) Math.min(state.remaining(gameTime, network.amountPerTick()), Integer.MAX_VALUE);
        if (limit <= 0) {
            return;
        }

        List<Held> sources = new ArrayList<>();
        List<Held> sinks = new ArrayList<>();
        for (NetworkEndpoint endpoint : network.endpoints()) {
            if (!level.isLoaded(endpoint.target())) {
                continue;
            }
            BarelyCoreFluidStorage handler =
                    BarelyCoreTransfers.fluids(level, endpoint.target(), endpoint.machineSide());
            if (handler == null) {
                continue;
            }
            Held held = new Held(endpoint, handler);
            if (endpoint.pulls()) {
                sources.add(held);
            }
            if (endpoint.pushes()) {
                sinks.add(held);
            }
        }

        if (sinks.isEmpty()) {
            return;
        }
        BarelyCoreFluidStack fluid = pickFluid(sources, sinks, limit);
        if (fluid.isEmpty()) {
            return;
        }
        String id = PipeConfigActions.fluidId(fluid.fluid());

        List<AmountMover.Port> sourcePorts = new ArrayList<>();
        List<DistributionMode> modes = new ArrayList<>();
        for (Held source : sources) {
            sourcePorts.add(new FluidPort(source, fluid, source.endpoint.allows(id)));
            modes.add(source.endpoint.distribution());
        }
        List<AmountMover.Port> sinkPorts = new ArrayList<>();
        for (Held sink : sinks) {
            sinkPorts.add(new FluidPort(sink, fluid, sink.endpoint.allows(id)));
        }
        long moved = AmountMover.move(sourcePorts, sinkPorts, modes.toArray(new DistributionMode[0]), limit, state);
        state.spend(gameTime, moved);
        state.moved(id, moved);
    }

    /**
     * The fluid of the first source that can really give some, that its own filter lets out and
     * that at least one sink's filter lets in; or the empty stack. Without the filter check a
     * filtered network could pick a fluid nobody may take and stall on it forever.
     */
    private static BarelyCoreFluidStack pickFluid(List<Held> sources, List<Held> sinks, int limit) {
        for (Held source : sources) {
            try {
                BarelyCoreFluidStorage handler = source.handler;
                for (int slot = 0; slot < handler.size(); slot++) {
                    BarelyCoreFluidStack candidate = handler.getStack(slot);
                    // A slot that lists a fluid may still refuse to give it, so ask before choosing.
                    if (candidate.isEmpty()) {
                        continue;
                    }
                    String id = PipeConfigActions.fluidId(candidate.fluid());
                    if (source.endpoint.allows(id) && anySinkAllows(sinks, id)
                            && handler.extract(slot, limit, true).amount() > 0) {
                        return candidate;
                    }
                }
            } catch (RuntimeException e) {
                TransferFaults.report(source.endpoint.target(), e);
            }
        }
        return BarelyCoreFluidStack.EMPTY;
    }

    private static boolean anySinkAllows(List<Held> sinks, String id) {
        for (Held sink : sinks) {
            if (sink.endpoint.allows(id)) {
                return true;
            }
        }
        return false;
    }

    private record Held(NetworkEndpoint endpoint, BarelyCoreFluidStorage handler) {
    }

    /**
     * A machine's fluid handler, restricted to the one fluid this step moves. A port whose filter
     * rejects that fluid reports nothing to give and no room, so the planner leaves it out.
     */
    private record FluidPort(Held held, BarelyCoreFluidStack fluid, boolean allowed) implements AmountMover.Port {
        /** Takes the fluid out of the tanks that hold it, first tank first. */
        private int take(int amount, boolean simulate) {
            int taken = 0;
            for (int tank = 0; tank < held.handler.size() && taken < amount; tank++) {
                if (FluidKind.same(held.handler.getStack(tank), fluid)) {
                    taken += held.handler.extract(tank, amount - taken, simulate).amount();
                }
            }
            return taken;
        }

        @Override
        public NetworkEndpoint endpoint() {
            return held.endpoint;
        }

        @Override
        public long available(long limit) {
            return allowed ? take((int) limit, true) : 0;
        }

        @Override
        public long accepting(long limit) {
            return allowed ? held.handler.insert(FluidKind.of(fluid, (int) limit), true) : 0;
        }

        @Override
        public long extract(long amount) {
            return allowed ? take((int) amount, false) : 0;
        }

        /**
         * Puts fluid in. This is also how a source gets back what the sinks did not take, and a
         * source only gave fluid its filter allows, so the filter never blocks a return.
         */
        @Override
        public long insert(long amount) {
            return held.handler.insert(FluidKind.of(fluid, (int) amount), false);
        }
    }
}
