package com.itmecasey.barelypipes.conduit.tool;

import com.itmecasey.barelycore.api.pipe.SidePart;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlock;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.conduit.PipeItem;
import com.itmecasey.barelypipes.conduit.config.PipeConfigActions;
import com.itmecasey.barelypipes.conduit.transfer.LaneNetwork;
import com.itmecasey.barelypipes.conduit.transfer.TransferNetworks;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import com.itmecasey.barelypipes.core.conduit.ConnectorSettings;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeTiers;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.PipeUpgrades;
import com.itmecasey.barelypipes.core.conduit.RunPlanner;
import com.itmecasey.barelypipes.registry.ModBlocks;
import com.itmecasey.barelypipes.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * What each mode of the Pipe Tool does to the world. Everything here works on a level, a
 * position or bundle and plain arguments, never on a player (a player only comes in as the
 * {@link Supply} pipes are drawn from), so it can be run from the self-test. The item class
 * only finds the target, calls one of these and hands the result to the player.
 */
public final class PipeToolActions {
    private PipeToolActions() {
    }

    /**
     * What an action did.
     *
     * @param success whether anything changed or was reported as intended
     * @param key     translation key of the message to show
     * @param args    arguments for the message
     * @param items   items to give back to the player (or drop if the inventory is full)
     */
    public record Result(boolean success, String key, List<Object> args, List<ItemStack> items) {
        static Result of(boolean success, String key, Object... args) {
            return new Result(success, key, List.of(args), List.of());
        }

        static Result of(boolean success, String key, List<ItemStack> items, Object... args) {
            return new Result(success, key, List.of(args), items);
        }

        /** The message as a chat component. */
        public Component message() {
            return Component.translatable(key, args.toArray());
        }
    }

    // --- Wrench ------------------------------------------------------------------------------

    /** Moves the pipe on to the next connection mode it supports at one face. */
    public static Result cycleMode(ConduitBundleBlockEntity entity, PipeType pipe, Face face) {
        PipeConfigActions.cycleMode(entity, pipe, face);
        return Result.of(true, "message.barelypipes.pipe_mode", pipeName(pipe), faceName(face),
                Component.translatable("connection_mode.barelypipes." + lower(entity.bundle().mode(pipe.lane(), face))));
    }

    /** Takes one pipe out of a bundle and hands back its item and upgrades. A bundle that ends up empty is removed. */
    public static Result remove(Level level, BlockPos pos, ConduitBundleBlockEntity entity, PipeType pipe) {
        List<ItemStack> items = new ArrayList<>();
        takeLane(entity, pipe, items);
        settle(level, pos, entity);
        return Result.of(true, "message.barelypipes.tool_removed", items, pipeName(pipe));
    }

    /** Takes one part off a side and hands back its item. What was in it drops. */
    public static Result removePart(ConduitBundleBlockEntity entity, SidePart part) {
        ItemStack item = part.item();
        entity.parts().remove(part.side());
        return Result.of(true, "message.barelypipes.tool_removed", List.of(item), item.getHoverName());
    }

    /**
     * Removes the pipe in its lane and adds what it was worth (the pipe item, its upgrades and
     * the Filter and Priority upgrades at its faces) to {@code into}.
     */
    private static void takeLane(ConduitBundleBlockEntity entity, PipeType type, List<ItemStack> into) {
        if (type == PipeType.STORAGE) {
            // The parts sit on this pipe, so they come off with it.
            for (SidePart part : entity.parts().all()) {
                into.add(part.item());
                entity.parts().remove(part.side());
            }
        }
        BundleState bundle = entity.bundle();
        int lane = type.lane();
        into.add(new ItemStack(ModItems.pipe(type, bundle.tier(lane)).get()));
        addUpgrades(into, bundle.speedUpgrades(lane), bundle.capacityUpgrades(lane));
        ConduitBundleBlock.addEndpointUpgrades(into, entity.endpoints(), lane);
        entity.endpoints().clearLane(lane);
        bundle.removeLane(lane);
    }

    private static void addUpgrades(List<ItemStack> into, int speed, int capacity) {
        if (speed > 0) {
            into.add(new ItemStack(ModItems.SPEED_UPGRADE.get(), speed));
        }
        if (capacity > 0) {
            into.add(new ItemStack(ModItems.CAPACITY_UPGRADE.get(), capacity));
        }
    }

    /** After a bundle lost pipes: show it breaking, then delete the block if it is empty or save and update the neighbors. */
    private static void settle(Level level, BlockPos pos, ConduitBundleBlockEntity entity) {
        level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, pos,
                net.minecraft.world.level.block.Block.getId(entity.getBlockState()));
        if (entity.bundle().set().isEmpty()) {
            level.removeBlock(pos, false);
        } else {
            entity.refreshConnections();
            entity.changed();
        }
    }

    // --- Tier upgrade ------------------------------------------------------------------------

    /**
     * Raises a pipe in a bundle to the tier of a held pipe item; {@link PipeItem} calls this when a
     * player uses a higher-tier pipe on a bundle that already holds that kind. Only upgrades: a
     * held pipe of the same or a lower tier changes nothing. Connections, modes and distribution
     * stay; upgrades are put back while there is room and the rest are returned, along with the
     * old pipe's item.
     *
     * @param held    the pipe item that supplies the new tier
     * @param consume whether to use up one of {@code held} (false in creative mode)
     */
    public static Result upgradeTier(ConduitBundleBlockEntity entity, PipeType pipe, ItemStack held, boolean consume) {
        BundleState bundle = entity.bundle();
        int lane = pipe.lane();
        if (!(held.getItem() instanceof PipeItem item) || item.type() != pipe || !PipeTiers.isTiered(pipe)
                || !bundle.set().contains(pipe) || item.tier().ordinal() <= bundle.tier(lane).ordinal()) {
            return Result.of(false, "message.barelypipes.pipe_tier_not_higher", pipeName(pipe), tierName(bundle.tier(lane)));
        }

        Tier oldTier = bundle.tier(lane);
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(ModItems.pipe(pipe, oldTier).get()));

        int speed = bundle.removeUpgrades(lane, PipeUpgrades.Kind.SPEED);
        int capacity = bundle.removeUpgrades(lane, PipeUpgrades.Kind.CAPACITY);
        bundle.setTier(lane, item.tier());
        // Put the upgrades back while there is room; whatever is left over goes back to the player.
        while (speed > 0 && bundle.addUpgrade(lane, PipeUpgrades.Kind.SPEED)) {
            speed--;
        }
        while (capacity > 0 && bundle.addUpgrade(lane, PipeUpgrades.Kind.CAPACITY)) {
            capacity--;
        }
        addUpgrades(items, speed, capacity);

        if (consume) {
            held.shrink(1);
        }
        entity.refreshConnections();
        entity.changed();
        return Result.of(true, "message.barelypipes.pipe_tier_upgraded", items, pipeName(pipe), tierName(item.tier()));
    }

    // --- Settings ----------------------------------------------------------------------------

    /**
     * Where the tool gets the pipes and upgrades it adds. A player's supply takes them
     * out of the inventory; in creative mode it has everything.
     */
    @FunctionalInterface
    public interface Supply {
        /** Gives nothing, so nothing can be added. */
        Supply NONE = item -> false;
        /** Has everything, for creative mode. */
        Supply UNLIMITED = item -> true;

        /** Takes one of an item; false if there is none. */
        boolean take(Item item);
    }

    /** The supply of a player: their inventory, or everything in creative mode. */
    public static Supply supplyOf(Player player) {
        if (player == null) {
            return Supply.NONE;
        }
        if (player.hasInfiniteMaterials()) {
            return Supply.UNLIMITED;
        }
        return item -> {
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(item)) {
                    stack.shrink(1);
                    return true;
                }
            }
            return false;
        };
    }

    /** Remembers the settings of one connector on the tool. */
    public static Result copy(ItemStack tool, ConduitBundleBlockEntity entity, PipeType pipe, Face face) {
        ToolStackData.setCopied(tool, ConnectorSettings.from(entity.bundle(), entity.endpoints(), pipe, face));
        return Result.of(true, "message.barelypipes.tool_copied", pipeName(pipe));
    }

    /**
     * Puts the remembered settings on a connector of the same kind of pipe. A Filter or Priority upgrade the settings need is
     * taken from the supply; without one, that part is left out and the message says so.
     */
    public static Result paste(ItemStack tool, ConduitBundleBlockEntity entity, PipeType pipe, Face face, Supply supply) {
        ConnectorSettings copied = ToolStackData.copied(tool);
        if (copied == null) {
            return Result.of(false, "message.barelypipes.tool_nothing_copied");
        }
        if (copied.type() != pipe) {
            return Result.of(false, "message.barelypipes.tool_wrong_pipe", pipeName(copied.type()));
        }
        net.minecraft.network.chat.MutableComponent missing = null;
        for (EndpointSettings.Upgrade upgrade : EndpointSettings.Upgrade.values()) {
            if (!copied.needs(upgrade) || entity.endpoints().has(pipe.lane(), face, upgrade)) {
                continue;
            }
            ItemStack needed = PipeConfigActions.endpointUpgradeStack(upgrade);
            if (supply.take(needed.getItem())) {
                entity.endpoints().install(pipe.lane(), face, upgrade);
            } else {
                missing = missing == null ? Component.empty().append(needed.getHoverName())
                        : missing.append(", ").append(needed.getHoverName());
            }
        }
        copied.applyTo(entity.bundle(), entity.endpoints(), face);
        entity.refreshConnections();
        entity.changed();
        return missing == null ? Result.of(true, "message.barelypipes.tool_pasted", pipeName(pipe))
                : Result.of(true, "message.barelypipes.tool_pasted_missing", pipeName(pipe), missing);
    }

    // --- Build -------------------------------------------------------------------------------

    /**
     * The pipe a new run is made of: the one in the off hand, or else the kind of pipe that was clicked, or else the first
     * pipe in the inventory; {@code null} if there is none.
     *
     * @param bundle  the clicked bundle, or {@code null}
     * @param pointed the pipe nearest the click in it, or {@code null}
     */
    public static @Nullable PipeItem pipeToLay(Player player, @Nullable ConduitBundleBlockEntity bundle, @Nullable PipeType pointed) {
        if (player.getOffhandItem().getItem() instanceof PipeItem held) {
            return held;
        }
        if (bundle != null && pointed != null) {
            return ModItems.pipe(pointed, bundle.bundle().tier(pointed.lane())).get();
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).getItem() instanceof PipeItem carried) {
                return carried;
            }
        }
        return null;
    }

    /** Remembers where a run starts and which pipe it is made of. */
    public static Result startRun(ServerLevel level, ItemStack tool, BlockPos pos, @Nullable PipeItem pipe) {
        if (pipe == null) {
            return Result.of(false, "message.barelypipes.tool_no_pipe");
        }
        ToolStackData.setRunStart(tool, new ToolStackData.RunStart(new RunPlanner.Pos(pos.getX(), pos.getY(), pos.getZ()),
                pipe.type(), pipe.tier(), level.dimension().identifier().toString()));
        return Result.of(true, "message.barelypipes.tool_run_start", new ItemStack(pipe).getHoverName());
    }

    /** Forgets a started run. */
    public static Result cancelRun(ItemStack tool) {
        ToolStackData.clearRunStart(tool);
        return Result.of(true, "message.barelypipes.tool_run_canceled");
    }

    /**
     * Lays the started run up to {@code pos}, both ends included. Bundles on the way get the pipe if they lack that kind, empty
     * spots (air, grass, anything a block can replace) a new bundle; other blocks, and spots {@code allowed} refuses (a claim
     * mod's protection), are skipped. It stops when the supply runs out.
     */
    public static Result finishRun(ServerLevel level, ItemStack tool, BlockPos pos, Supply supply, Predicate<BlockPos> allowed) {
        ToolStackData.RunStart start = ToolStackData.runStart(tool);
        ToolStackData.clearRunStart(tool);
        if (start == null || !start.dimension().equals(level.dimension().identifier().toString())) {
            return Result.of(false, "message.barelypipes.tool_run_canceled");
        }
        List<RunPlanner.Pos> run = RunPlanner.line(start.pos(), new RunPlanner.Pos(pos.getX(), pos.getY(), pos.getZ()));
        if (run.isEmpty()) {
            return Result.of(false, "message.barelypipes.tool_run_invalid", RunPlanner.MAX_LENGTH);
        }
        PipeItem item = ModItems.pipe(start.pipe(), start.tier()).get();
        int wanted = 0;
        int placed = 0;
        for (RunPlanner.Pos step : run) {
            BlockPos at = new BlockPos(step.x(), step.y(), step.z());
            if (!level.isLoaded(at)) {
                continue;
            }
            ConduitBundleBlockEntity entity = level.getBlockEntity(at) instanceof ConduitBundleBlockEntity bundle ? bundle : null;
            boolean fits = entity != null ? !entity.bundle().set().hasLaneFor(start.pipe()) : level.getBlockState(at).canBeReplaced();
            if (!fits || !allowed.test(at)) {
                continue;
            }
            wanted++;
            if (placed < wanted - 1 || !supply.take(item)) {
                continue;
            }
            if (entity == null) {
                level.setBlock(at, ModBlocks.CONDUIT_BUNDLE.get().defaultBlockState(), Block.UPDATE_ALL);
                entity = (ConduitBundleBlockEntity) level.getBlockEntity(at);
            }
            entity.addPipe(start.pipe(), start.tier());
            placed++;
        }
        if (placed > 0) {
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return Result.of(placed > 0, "message.barelypipes.tool_run_built", placed, wanted, new ItemStack(item).getHoverName());
    }

    // --- Network -----------------------------------------------------------------------------

    /** Every bundle of a pipe's network, for the outline; empty if the pipe is in no network. */
    public static List<BlockPos> networkMembers(ServerLevel level, BlockPos pos, PipeType pipe) {
        LaneNetwork network = TransferNetworks.networkFor(level, pos, pipe);
        return network == null ? List.of() : network.members();
    }

    // --- Names -------------------------------------------------------------------------------

    private static Component pipeName(PipeType pipe) {
        return Component.translatable("pipe.barelypipes." + pipe.id());
    }

    private static Component faceName(Face face) {
        return Component.translatable("face.barelypipes." + lower(face));
    }

    private static Component tierName(Tier tier) {
        return Component.translatable("tier.barelypipes." + tier.id());
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
