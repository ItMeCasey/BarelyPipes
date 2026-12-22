package com.itmecasey.barelypipes.conduit.tool;

import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.pipe.SidePart;
import com.itmecasey.barelypipes.conduit.ConduitBundleBlockEntity;
import com.itmecasey.barelypipes.conduit.config.PipeConfigActions;
import com.itmecasey.barelypipes.core.conduit.ConduitLayout;
import com.itmecasey.barelypipes.core.conduit.Face;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.ToolMode;
import com.itmecasey.barelypipes.core.protect.ProtectionAction;
import com.itmecasey.barelypipes.protect.Protection;
import com.itmecasey.barelypipes.protect.ToolGuard;
import com.itmecasey.barelypipes.world.OutlineParticles;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Pipe Tool. Using it on open air moves to its next mode, which its name shows; using it on a
 * pipe does what the mode says, to the pipe nearest the crosshair. While it is held, the network of
 * the pipe in view is outlined for the player. What it remembers lives on the stack, see
 * {@link ToolStackData}; the actions themselves are in {@link PipeToolActions}.
 */
public class PipeToolItem extends Item {
    /** How often the network in view is outlined again, in ticks. */
    private static final int OUTLINE_TICKS = 10;

    public PipeToolItem(Properties properties) {
        super(properties);
    }

    /** Call once while the mod is being constructed. */
    public static void init() {
        // A run may start or end at a chest or a machine, whose own right-click would otherwise come first.
        BarelyCoreEvents.rightClickBlock((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PipeToolItem) || ToolStackData.mode(stack) != ToolMode.BUILD || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            return build(level, player, stack, hit.getBlockPos(), hit);
        });
    }

    /** The mode is part of the name, so the game shows it when the tool is picked or its mode changes. */
    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.barelypipes.conduit_tool.mode", super.getName(stack), modeName(ToolStackData.mode(stack)));
    }

    /** Use in the air moves to the next mode. A click that missed a pipe but would hit another block does nothing. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (player.isSecondaryUseActive()) {
                if (ToolStackData.runStart(stack) != null) {
                    tell(player, PipeToolActions.cancelRun(stack));
                }
            } else {
                ToolStackData.setMode(stack, ToolStackData.mode(stack).next());
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack tool = context.getItemInHand();
        Player player = context.getPlayer();
        ToolMode mode = ToolStackData.mode(tool);
        if (mode == ToolMode.BUILD) {
            return player == null ? InteractionResult.PASS : build(level, player, tool, pos,
                    new BlockHitResult(context.getClickLocation(), context.getClickedFace(), pos, context.isInside()));
        }
        if (!(level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity entity)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        // Where the crosshair hit, in pixels inside the block.
        Vec3 local = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ()).scale(16.0);
        PipeType pipe = ConduitLayout.of(entity.bundle()).nearestPipe(local.x, local.y, local.z);
        if (pipe == null) {
            return InteractionResult.PASS;
        }
        boolean sneaking = context.isSecondaryUseActive();
        SidePart part = entity.parts().at(context.getClickLocation());
        PipeToolActions.Result result;
        if (part != null) {
            if (mode != ToolMode.WRENCH || !sneaking) {
                return InteractionResult.PASS;
            }
            if (!Protection.mayPlayerAct(player, pos, ProtectionAction.BREAK_BLOCK)) {
                ToolGuard.refuse(player);
                return InteractionResult.FAIL;
            }
            result = PipeToolActions.removePart(entity, part);
        } else if (mode == ToolMode.WRENCH) {
            if (!Protection.mayPlayerAct(player, pos, sneaking ? ProtectionAction.BREAK_BLOCK : ProtectionAction.USE_BLOCK)) {
                ToolGuard.refuse(player);
                return InteractionResult.FAIL;
            }
            result = sneaking ? PipeToolActions.remove(level, pos, entity, pipe)
                    : PipeToolActions.cycleMode(entity, pipe, PipeConfigActions.faceOf(entity.bundle(), local.x, local.y, local.z,
                            Face.byIndex(context.getClickedFace().get3DDataValue())));
        } else {
            PipeConfigActions.Target target = PipeConfigActions.resolveTarget(entity.bundle(), local.x, local.y, local.z);
            if (target == null) {
                return InteractionResult.PASS;
            }
            if (sneaking) {
                result = PipeToolActions.copy(tool, entity, target.pipe(), target.face());
            } else if (Protection.mayPlayerAct(player, pos, ProtectionAction.USE_BLOCK)) {
                result = PipeToolActions.paste(tool, entity, target.pipe(), target.face(), PipeToolActions.supplyOf(player));
            } else {
                ToolGuard.refuse(player);
                return InteractionResult.FAIL;
            }
        }
        if (player != null) {
            if (!player.getAbilities().instabuild) {
                for (ItemStack back : result.items()) {
                    giveOrDrop(player, back);
                }
            }
            tell(player, result);
        }
        return InteractionResult.CONSUME;
    }

    /** One click in build mode: a click on a bundle means that bundle, a click on any other block the spot in front of the clicked face. */
    private static InteractionResult build(Level level, Player player, ItemStack tool, BlockPos clicked, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            tell(player, PipeToolActions.cancelRun(tool));
            return InteractionResult.CONSUME;
        }
        ConduitBundleBlockEntity bundle = level.getBlockEntity(clicked) instanceof ConduitBundleBlockEntity entity ? entity : null;
        BlockPos pos = bundle != null || level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(hit.getDirection());
        ToolGuard guard = new ToolGuard(player, ProtectionAction.PLACE_BLOCK);
        PipeToolActions.Result result;
        if (ToolStackData.runStart(tool) == null) {
            Vec3 local = hit.getLocation().subtract(clicked.getX(), clicked.getY(), clicked.getZ()).scale(16.0);
            PipeType pointed = bundle == null ? null : ConduitLayout.of(bundle.bundle()).nearestPipe(local.x, local.y, local.z);
            result = PipeToolActions.startRun(serverLevel, tool, pos, PipeToolActions.pipeToLay(player, bundle, pointed));
        } else {
            result = PipeToolActions.finishRun(serverLevel, tool, pos, PipeToolActions.supplyOf(player), guard);
        }
        guard.report();
        tell(player, result);
        return InteractionResult.CONSUME;
    }

    /** Outlines the network of the pipe the holder looks at. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        if (!(entity instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)
                || player.getMainHandItem() != stack || serverLevel.getGameTime() % OUTLINE_TICKS != 0) {
            return;
        }
        BlockHitResult hit = getPlayerPOVHitResult(serverLevel, player, ClipContext.Fluid.NONE);
        BlockPos pos = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !(serverLevel.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle)) {
            return;
        }
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()).scale(16.0);
        PipeType pipe = ConduitLayout.of(bundle.bundle()).nearestPipe(local.x, local.y, local.z);
        if (pipe != null) {
            OutlineParticles.show(player, serverLevel, PipeToolActions.networkMembers(serverLevel, pos, pipe));
        }
    }

    private static void tell(Player player, PipeToolActions.Result result) {
        player.sendOverlayMessage(result.message());
    }

    /** The translated name of a mode. */
    public static Component modeName(ToolMode mode) {
        return Component.translatable("tool_mode.barelypipes." + mode.name().toLowerCase(Locale.ROOT));
    }

    /** Puts the stack in the inventory, dropping whatever does not fit at the player's feet. */
    public static void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), stack);
        }
    }
}
