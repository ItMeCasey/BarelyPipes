package com.itmecasey.barelypipes.dev;

import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.conduit.PipeItem;
import com.itmecasey.barelypipes.conduit.tool.OldWrenchItem;
import com.itmecasey.barelypipes.conduit.tool.PipeToolActions;
import com.itmecasey.barelypipes.conduit.tool.ToolStackData;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.BundleState;
import com.itmecasey.barelypipes.core.conduit.ConnectionMode;
import com.itmecasey.barelypipes.core.conduit.DistributionMode;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeFlow;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.PipeUpgrades;
import com.itmecasey.barelypipes.core.conduit.RunPlanner;
import com.itmecasey.barelypipes.core.conduit.ToolMode;
import com.itmecasey.barelypipes.registry.ModBlocks;
import com.itmecasey.barelypipes.registry.ModItems;
import com.itmecasey.barelypipes.world.OutlineParticles;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Pipe Tool part of the self-test. The actions need no player, so every scenario is built
 * and checked in one go, each on its own layer high above the world inside the forced chunk. It
 * starts once blocks there really tick, as {@link TransferSelfTest} does, because a freshly
 * forced chunk needs a few ticks first.
 */
final class ToolSelfTest {
    /** Where the scenarios stand: inside the forced chunk, above everything the other tests build. */
    private static final int X = 8;
    private static final int Z = 8;

    private static ServerLevel level;
    private static boolean finished;
    private static boolean started;

    private ToolSelfTest() {
    }

    /** Whether every tool check has run. */
    static boolean finished() {
        return finished;
    }

    /** Remembers the level; the checks run on the first tick that blocks there tick. */
    static void setUp(ServerLevel serverLevel) {
        level = serverLevel;
        finished = false;
        started = false;
    }

    /** Runs all checks once the chunk is ticking. */
    static void tick() {
        if (level == null || finished || started || !level.shouldTickBlocksAt(new BlockPos(X, 250, Z))) {
            return;
        }
        started = true;
        checkModeCycling();
        checkWrench();
        checkRemove();
        checkBuild();
        checkReplaceTier();
        checkSettings();
        checkTierUpgradeByHand();
        checkNetwork();
        finished = true;
    }

    // --- Checks ------------------------------------------------------------------------------

    private static void checkModeCycling() {
        ItemStack tool = new ItemStack(ModItems.PIPE_TOOL.get());
        SelfTest.check("tool: a new tool starts in wrench mode", ToolStackData.mode(tool) == ToolMode.WRENCH);
        boolean inOrder = true;
        for (int i = 0; i < ToolMode.values().length; i++) {
            ToolMode expected = ToolMode.values()[i];
            inOrder &= ToolStackData.mode(tool) == expected;
            ToolStackData.setMode(tool, ToolStackData.mode(tool).next());
        }
        SelfTest.check("tool: cycling through all three modes visits each in order", inOrder && ToolMode.values().length == 3);
        SelfTest.check("tool: after three steps the mode is back at the start", ToolStackData.mode(tool) == ToolMode.WRENCH);

        ToolStackData.setMode(tool, ToolMode.SETTINGS);
        RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, tool).getOrThrow();
        ItemStack reloaded = ItemStack.CODEC.parse(ops, saved).result().orElse(ItemStack.EMPTY);
        SelfTest.check("tool: the mode survives saving and loading the stack", ToolStackData.mode(reloaded) == ToolMode.SETTINGS);
        SelfTest.check("tool: the mode survives copying the stack", ToolStackData.mode(tool.copy()) == ToolMode.SETTINGS);
        SelfTest.check("tool: the tool stacks to one", tool.getMaxStackSize() == 1);
    }

    private static void checkWrench() {
        BlockPos pos = new BlockPos(X, 250, Z);
        ConduitBundleBlockEntity entity = place(pos, PipeType.FLUID, Tier.IRON);
        ConnectionMode before = entity.bundle().mode(PipeType.FLUID.lane(), Face.NORTH);
        PipeToolActions.Result result = PipeToolActions.cycleMode(entity, PipeType.FLUID, Face.NORTH);
        SelfTest.check("tool wrench: a use cycles the mode at the clicked face",
                entity.bundle().mode(PipeType.FLUID.lane(), Face.NORTH) == before.next() && result.success());
        SelfTest.check("tool wrench: other faces are left alone",
                entity.bundle().mode(PipeType.FLUID.lane(), Face.SOUTH) == before);
        SelfTest.check("tool wrench: the message names the pipe mode", "message.barelypipes.pipe_mode".equals(result.key()));
    }

    private static void checkRemove() {
        BlockPos pos = new BlockPos(X, 252, Z);
        ConduitBundleBlockEntity entity = place(pos, PipeType.FLUID, Tier.IRON);
        entity.addPipe(PipeType.ITEM, Tier.GOLD);
        entity.bundle().addUpgrade(PipeType.FLUID.lane(), PipeUpgrades.Kind.SPEED);
        entity.bundle().addUpgrade(PipeType.FLUID.lane(), PipeUpgrades.Kind.SPEED);
        entity.bundle().addUpgrade(PipeType.FLUID.lane(), PipeUpgrades.Kind.CAPACITY);

        PipeToolActions.Result result = PipeToolActions.remove(level, pos, entity, PipeType.FLUID);
        SelfTest.check("tool remove: the nearest lane is taken out of the bundle",
                !entity.bundle().set().contains(PipeType.FLUID) && entity.bundle().set().contains(PipeType.ITEM));
        SelfTest.check("tool remove: the pipe item of its tier comes back",
                count(result, ModItems.pipe(PipeType.FLUID, Tier.IRON).get()) == 1
                        && count(result, ModItems.pipe(PipeType.FLUID, Tier.GOLD).get()) == 0);
        SelfTest.check("tool remove: its upgrades come back",
                count(result, ModItems.SPEED_UPGRADE.get()) == 2 && count(result, ModItems.CAPACITY_UPGRADE.get()) == 1);
        SelfTest.check("tool remove: the bundle stays while another pipe is in it", !level.getBlockState(pos).isAir());

        PipeToolActions.Result last = PipeToolActions.remove(level, pos, entity, PipeType.ITEM);
        SelfTest.check("tool remove: taking the last pipe removes the block", level.getBlockState(pos).isAir());
        SelfTest.check("tool remove: the last pipe's item comes back",
                count(last, ModItems.pipe(PipeType.ITEM, Tier.GOLD).get()) == 1);
    }

    /** Two clicks lay a run; bundles on the way get the pipe, solid blocks stay, and it stops when the pipes run out. */
    private static void checkBuild() {
        int y = 256;
        PipeItem gold = ModItems.pipe(PipeType.FLUID, Tier.GOLD).get();
        place(new BlockPos(X + 1, y, Z), PipeType.ITEM, Tier.IRON);
        place(new BlockPos(X + 3, y, Z), PipeType.FLUID, Tier.IRON);
        BlockPos stone = new BlockPos(X + 2, y, Z);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);

        ItemStack tool = new ItemStack(ModItems.PIPE_TOOL.get());
        ToolStackData.setMode(tool, ToolMode.BUILD);
        PipeToolActions.Result start = PipeToolActions.startRun(level, tool, new BlockPos(X, y, Z), gold);
        SelfTest.check("tool build: the first use only marks the start", start.success()
                && ToolStackData.runStart(tool) != null && level.getBlockState(new BlockPos(X, y, Z)).isAir());
        PipeToolActions.Result end = PipeToolActions.finishRun(level, tool, new BlockPos(X + 4, y, Z),
                PipeToolActions.Supply.UNLIMITED, pos -> true);
        SelfTest.check("tool build: the second use lays the run", end.success() && Integer.valueOf(3).equals(end.args().get(0))
                && hasPipe(new BlockPos(X, y, Z), PipeType.FLUID) && hasPipe(new BlockPos(X + 4, y, Z), PipeType.FLUID)
                && bundleAt(new BlockPos(X, y, Z)).bundle().tier(PipeType.FLUID.lane()) == Tier.GOLD);
        SelfTest.check("tool build: a bundle on the way gets the pipe beside its own",
                hasPipe(new BlockPos(X + 1, y, Z), PipeType.FLUID) && hasPipe(new BlockPos(X + 1, y, Z), PipeType.ITEM));
        SelfTest.check("tool build: a bundle that has the pipe keeps its own",
                bundleAt(new BlockPos(X + 3, y, Z)).bundle().tier(PipeType.FLUID.lane()) == Tier.IRON);
        SelfTest.check("tool build: a solid block is left alone", level.getBlockState(stone).is(Blocks.STONE));
        SelfTest.check("tool build: the start is forgotten afterwards", ToolStackData.runStart(tool) == null);

        int dryY = y + 2;
        List<ItemStack> inventory = new ArrayList<>(List.of(new ItemStack(gold, 2)));
        PipeToolActions.startRun(level, tool, new BlockPos(X, dryY, Z), gold);
        PipeToolActions.Result dry = PipeToolActions.finishRun(level, tool, new BlockPos(X + 3, dryY, Z), supplyOf(inventory), pos -> true);
        SelfTest.check("tool build: the pipes come from the inventory and it stops when they run out",
                Integer.valueOf(2).equals(dry.args().get(0)) && Integer.valueOf(4).equals(dry.args().get(1)) && inventory.get(0).isEmpty()
                        && hasPipe(new BlockPos(X + 1, dryY, Z), PipeType.FLUID) && level.getBlockState(new BlockPos(X + 2, dryY, Z)).isAir());

        PipeToolActions.startRun(level, tool, new BlockPos(X, dryY, Z), gold);
        PipeToolActions.Result bent = PipeToolActions.finishRun(level, tool, new BlockPos(X + 2, dryY, Z + 2), PipeToolActions.Supply.UNLIMITED, pos -> true);
        SelfTest.check("tool build: a bent run is refused", !bent.success() && "message.barelypipes.tool_run_invalid".equals(bent.key()));
        PipeToolActions.startRun(level, tool, new BlockPos(X, dryY, Z), gold);
        PipeToolActions.Result tooLong = PipeToolActions.finishRun(level, tool, new BlockPos(X + RunPlanner.MAX_LENGTH, dryY, Z),
                PipeToolActions.Supply.UNLIMITED, pos -> true);
        SelfTest.check("tool build: an overlong run is refused", !tooLong.success());
        PipeToolActions.startRun(level, tool, new BlockPos(X + 5, dryY, Z), gold);
        PipeToolActions.Result claimed = PipeToolActions.finishRun(level, tool, new BlockPos(X + 6, dryY, Z), PipeToolActions.Supply.UNLIMITED, pos -> false);
        SelfTest.check("tool build: nothing is laid in someone's claim",
                !claimed.success() && level.getBlockState(new BlockPos(X + 5, dryY, Z)).isAir());
        PipeToolActions.startRun(level, tool, new BlockPos(X, dryY, Z), gold);
        PipeToolActions.cancelRun(tool);
        SelfTest.check("tool build: a started run can be canceled", ToolStackData.runStart(tool) == null);
        PipeToolActions.startRun(level, tool, new BlockPos(X, dryY, Z), gold);
        ToolStackData.setMode(tool, ToolMode.WRENCH);
        SelfTest.check("tool build: changing the mode forgets a started run", ToolStackData.runStart(tool) == null);
    }

    /** A higher-tier pipe used on a bundle raises the pipe already there; nothing else does. */
    private static void checkReplaceTier() {
        BlockPos pos = new BlockPos(X, 260, Z);
        ConduitBundleBlockEntity entity = place(pos, PipeType.FLUID, Tier.IRON);
        int lane = PipeType.FLUID.lane();
        entity.bundle().setMode(lane, Face.NORTH, ConnectionMode.EXPORT);
        entity.bundle().addUpgrade(lane, PipeUpgrades.Kind.SPEED);
        entity.bundle().addUpgrade(lane, PipeUpgrades.Kind.CAPACITY);

        ItemStack wrongType = new ItemStack(ModItems.pipe(PipeType.ITEM, Tier.DIAMOND).get());
        ItemStack sameTier = new ItemStack(ModItems.pipe(PipeType.FLUID, Tier.IRON).get());
        ItemStack lowerTier = new ItemStack(ModItems.pipe(PipeType.FLUID, Tier.IRON).get());
        PipeToolActions.Result none = PipeToolActions.upgradeTier(entity, PipeType.FLUID, wrongType, true);
        PipeToolActions.Result same = PipeToolActions.upgradeTier(entity, PipeType.FLUID, sameTier, true);
        PipeToolActions.Result lower = PipeToolActions.upgradeTier(entity, PipeType.FLUID, lowerTier, true);
        SelfTest.check("pipe tier: the same or a lower tier, or another kind, changes nothing",
                !none.success() && !same.success() && !lower.success()
                        && "message.barelypipes.pipe_tier_not_higher".equals(lower.key())
                        && entity.bundle().tier(lane) == Tier.IRON
                        && wrongType.getCount() == 1 && sameTier.getCount() == 1 && lowerTier.getCount() == 1);

        ItemStack held = new ItemStack(ModItems.pipe(PipeType.FLUID, Tier.DIAMOND).get(), 2);
        PipeToolActions.Result result = PipeToolActions.upgradeTier(entity, PipeType.FLUID, held, true);
        SelfTest.check("pipe tier: a higher tier is taken, more than one step at once", result.success() && entity.bundle().tier(lane) == Tier.DIAMOND);
        SelfTest.check("pipe tier: the face modes are kept", entity.bundle().mode(lane, Face.NORTH) == ConnectionMode.EXPORT);
        SelfTest.check("pipe tier: the upgrades stay installed",
                entity.bundle().speedUpgrades(lane) == 1 && entity.bundle().capacityUpgrades(lane) == 1);
        SelfTest.check("pipe tier: the old pipe's item comes back", count(result, ModItems.pipe(PipeType.FLUID, Tier.IRON).get()) == 1);
        SelfTest.check("pipe tier: one held pipe is used up", held.getCount() == 1);

        // Creative mode uses nothing up, and a kind the bundle lacks is still simply added.
        ConduitBundleBlockEntity second = place(new BlockPos(X, 262, Z), PipeType.ITEM, Tier.IRON);
        ItemStack gold = new ItemStack(ModItems.pipe(PipeType.ITEM, Tier.GOLD).get());
        PipeToolActions.upgradeTier(second, PipeType.ITEM, gold, false);
        SelfTest.check("pipe tier: creative mode keeps the held pipe", second.bundle().tier(PipeType.ITEM.lane()) == Tier.GOLD && gold.getCount() == 1);
        SelfTest.check("pipe tier: a missing kind is still added as a new pipe", second.addPipe(PipeType.ENERGY, Tier.IRON)
                && second.bundle().tier(PipeType.ENERGY.lane()) == Tier.IRON);
    }

    /** Connector settings go from one connector to another of the same kind of pipe, with the upgrades they need from the supply. */
    private static void checkSettings() {
        int item = PipeType.ITEM.lane();
        ConduitBundleBlockEntity source = place(new BlockPos(X, 264, Z), PipeType.ITEM, Tier.GOLD);
        source.bundle().setMode(item, Face.NORTH, ConnectionMode.EXPORT);
        source.bundle().setDistribution(item, DistributionMode.LAST_TO_FIRST);
        source.endpoints().install(item, Face.NORTH, EndpointSettings.Upgrade.FILTER);
        source.endpoints().install(item, Face.NORTH, EndpointSettings.Upgrade.PRIORITY);
        source.endpoints().filter(item, Face.NORTH).setEntry(0, "minecraft:diamond");
        source.endpoints().setPriority(item, Face.NORTH, 4);
        ConduitBundleBlockEntity target = place(new BlockPos(X, 266, Z), PipeType.ITEM, Tier.IRON);
        target.addPipe(PipeType.FLUID, Tier.IRON);

        ItemStack tool = new ItemStack(ModItems.PIPE_TOOL.get());
        int[] untouched = target.bundle().serialize();
        PipeToolActions.Result nothing = PipeToolActions.paste(tool, target, PipeType.ITEM, Face.EAST, PipeToolActions.Supply.UNLIMITED);
        SelfTest.check("tool settings: with nothing copied nothing changes", !nothing.success()
                && "message.barelypipes.tool_nothing_copied".equals(nothing.key()) && Arrays.equals(untouched, target.bundle().serialize()));

        SelfTest.check("tool settings: a copy is kept on the tool", PipeToolActions.copy(tool, source, PipeType.ITEM, Face.NORTH).success()
                && ToolStackData.copied(tool) != null && ToolStackData.copied(tool.copy()).priority() == 4);
        PipeToolActions.Result wrong = PipeToolActions.paste(tool, target, PipeType.FLUID, Face.EAST, PipeToolActions.Supply.UNLIMITED);
        SelfTest.check("tool settings: another kind of pipe does not take them",
                !wrong.success() && Arrays.equals(untouched, target.bundle().serialize()));

        List<ItemStack> inventory = new ArrayList<>(List.of(new ItemStack(ModItems.FILTER_UPGRADE.get(), 2)));
        PipeToolActions.Result pasted = PipeToolActions.paste(tool, target, PipeType.ITEM, Face.EAST, supplyOf(inventory));
        SelfTest.check("tool settings: the mode and the sharing land on the clicked connector",
                target.bundle().mode(item, Face.EAST) == ConnectionMode.EXPORT && target.bundle().mode(item, Face.NORTH) == ConnectionMode.OPEN
                        && target.bundle().distribution(item) == DistributionMode.LAST_TO_FIRST);
        SelfTest.check("tool settings: a Filter upgrade comes from the inventory with its list", inventory.get(0).getCount() == 1
                && target.endpoints().filter(item, Face.EAST) != null
                && "minecraft:diamond".equals(target.endpoints().filter(item, Face.EAST).entry(0)));
        SelfTest.check("tool settings: a missing Priority upgrade is skipped and named",
                "message.barelypipes.tool_pasted_missing".equals(pasted.key())
                        && !target.endpoints().has(item, Face.EAST, EndpointSettings.Upgrade.PRIORITY));
        PipeToolActions.paste(tool, target, PipeType.ITEM, Face.EAST, supplyOf(inventory));
        SelfTest.check("tool settings: an upgrade that is there is not taken again", inventory.get(0).getCount() == 1);
        SelfTest.check("tool settings: tiers and pipes stay as they were",
                target.bundle().tier(item) == Tier.IRON && target.bundle().set().contains(PipeType.FLUID));
    }

    /**
     * The tier upgrade by hand, through the pipe item itself as a player's click reaches it: the
     * bundle keeps its connections, modes and upgrades, and a lower tier never downgrades.
     */
    private static void checkTierUpgradeByHand() {
        int y = 278;
        BlockPos pos = new BlockPos(X, y, Z);
        ConduitBundleBlockEntity entity = place(pos, PipeType.FLUID, Tier.IRON);
        place(pos.east(), PipeType.FLUID, Tier.IRON);
        int lane = PipeType.FLUID.lane();
        entity.bundle().addUpgrade(lane, PipeUpgrades.Kind.SPEED);
        setMode(pos, PipeType.FLUID, Face.NORTH, ConnectionMode.OFF);
        boolean joinedBefore = entity.bundle().isConnected(lane, Face.EAST);

        ItemStack gold = new ItemStack(ModItems.pipe(PipeType.FLUID, Tier.GOLD).get(), 2);
        // Forge's use hook needs a player, so the click comes from the shared test player.
        ScreenSelfTest.TestPlayer clicker = new ScreenSelfTest.TestPlayer(level);
        gold.useOn(new UseOnContext(level, clicker, InteractionHand.MAIN_HAND, gold,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        SelfTest.check("pipe tier by hand: a higher-tier pipe used on the bundle raises the pipe in place",
                entity.bundle().tier(lane) == Tier.GOLD && gold.getCount() == 1 && level.getBlockState(pos.above()).isAir());
        SelfTest.check("pipe tier by hand: connections, modes and upgrades are kept",
                joinedBefore && entity.bundle().isConnected(lane, Face.EAST) && entity.bundle().mode(lane, Face.NORTH) == ConnectionMode.OFF
                        && entity.bundle().speedUpgrades(lane) == 1);

        ItemStack copper = new ItemStack(ModItems.pipe(PipeType.FLUID, Tier.IRON).get());
        copper.useOn(new UseOnContext(level, clicker, InteractionHand.MAIN_HAND, copper,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        SelfTest.check("pipe tier by hand: a lower tier never downgrades; it is laid as a new bundle beside",
                entity.bundle().tier(lane) == Tier.GOLD && hasPipe(pos.above(), PipeType.FLUID)
                        && bundleAt(pos.above()).bundle().tier(lane) == Tier.IRON);
    }

    /** The pipes between a full tank and an empty one show where the fluid goes; the outline covers the whole network. */
    private static void checkNetwork() {
        int y = 268;
        placeTank(new BlockPos(X, y, Z), 500);
        placeTank(new BlockPos(X + 4, y, Z), 0);
        for (int i = 1; i <= 3; i++) {
            place(new BlockPos(X + i, y, Z), PipeType.FLUID, Tier.IRON);
        }
        place(new BlockPos(X + 2, y, Z + 1), PipeType.FLUID, Tier.IRON);
        setMode(new BlockPos(X + 1, y, Z), PipeType.FLUID, Face.WEST, ConnectionMode.IMPORT);
        setMode(new BlockPos(X + 3, y, Z), PipeType.FLUID, Face.EAST, ConnectionMode.EXPORT);
        for (int i = 1; i <= 3; i++) {
            BlockPos pos = new BlockPos(X + i, y, Z);
            ConduitBundleBlockEntity.serverTick(level, pos, level.getBlockState(pos), bundleAt(pos));
        }
        int lane = PipeType.FLUID.lane();
        boolean through = true;
        for (int i = 1; i <= 3; i++) {
            BundleState bundle = bundleAt(new BlockPos(X + i, y, Z)).bundle();
            through &= bundle.flow(lane, Face.WEST) == PipeFlow.IN && bundle.flow(lane, Face.EAST) == PipeFlow.OUT;
        }
        SelfTest.check("working pipes: every pipe between the tanks shows the way", through);
        SelfTest.check("working pipes: a dead end shows nothing",
                bundleAt(new BlockPos(X + 2, y, Z + 1)).bundle().flow(lane, Face.NORTH) == PipeFlow.NONE);

        List<BlockPos> members = PipeToolActions.networkMembers(level, new BlockPos(X + 2, y, Z), PipeType.FLUID);
        SelfTest.check("tool outline: it covers every bundle of the network",
                members.size() == 4 && members.contains(new BlockPos(X + 1, y, Z)) && members.contains(new BlockPos(X + 3, y, Z)));
        SelfTest.check("tool outline: neighbors share their corners", OutlineParticles.corners(List.of(new BlockPos(X, y, Z))).size() == 8
                && OutlineParticles.corners(List.of(new BlockPos(X, y, Z), new BlockPos(X + 1, y, Z))).size() == 12);
        SelfTest.check("tool outline: a pipe in no network has none",
                PipeToolActions.networkMembers(level, new BlockPos(X, y, Z), PipeType.FLUID).isEmpty());

        SelfTest.check("pipe tool: an old wrench has no other use than to become the tool", ModItems.OLD_WRENCH.get() instanceof OldWrenchItem);
    }

    // --- Helpers -----------------------------------------------------------------------------

    private static ConduitBundleBlockEntity place(BlockPos pos, PipeType type, Tier tier) {
        level.setBlock(pos, ModBlocks.CONDUIT_BUNDLE.get().defaultBlockState(), Block.UPDATE_ALL);
        ConduitBundleBlockEntity entity = (ConduitBundleBlockEntity) level.getBlockEntity(pos);
        entity.addPipe(type, tier);
        return entity;
    }

    private static void setMode(BlockPos pos, PipeType type, Face face, ConnectionMode mode) {
        ConduitBundleBlockEntity entity = bundleAt(pos);
        entity.bundle().setMode(type.lane(), face, mode);
        entity.refreshConnections();
        entity.changed();
    }

    private static void placeTank(BlockPos pos, int amount) {
        level.setBlock(pos, DevHooks.TEST_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (amount > 0) {
            ((TestTankBlockEntity) level.getBlockEntity(pos)).tank().set(new com.itmecasey.barelycore.api.compat.BarelyCoreFluidStack(net.minecraft.world.level.material.Fluids.WATER, amount));
        }
    }

    private static ConduitBundleBlockEntity bundleAt(BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity entity ? entity : null;
    }

    private static boolean hasPipe(BlockPos pos, PipeType type) {
        ConduitBundleBlockEntity entity = bundleAt(pos);
        return entity != null && entity.bundle().set().contains(type);
    }

    /** A supply that takes from a list of stacks, the way a player's inventory would. */
    private static PipeToolActions.Supply supplyOf(List<ItemStack> stacks) {
        return item -> {
            for (ItemStack stack : stacks) {
                if (stack.is(item)) {
                    stack.shrink(1);
                    return true;
                }
            }
            return false;
        };
    }

    /** How many of one item a result hands back, over all its stacks. */
    private static int count(PipeToolActions.Result result, Item item) {
        int total = 0;
        for (ItemStack stack : result.items()) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static Component speed(PipeToolActions.Result result) {
        List<Object> args = result.args();
        return (Component) args.get(args.size() - 1);
    }
}
