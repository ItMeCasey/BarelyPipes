package com.itmecasey.barelypipes.registry;

import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.conduit.EndpointUpgradeItem;
import com.itmecasey.barelypipes.conduit.PipeItem;
import com.itmecasey.barelypipes.conduit.UpgradeItem;
import com.itmecasey.barelypipes.conduit.tool.OldWrenchItem;
import com.itmecasey.barelypipes.conduit.tool.PipeToolItem;
import com.itmecasey.barelypipes.core.Tier;
import com.itmecasey.barelypipes.core.conduit.EndpointSettings;
import com.itmecasey.barelypipes.core.conduit.PipeTiers;
import com.itmecasey.barelypipes.core.conduit.PipeType;
import com.itmecasey.barelypipes.core.conduit.PipeUpgrades;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;

/** Every item Barely Pipes adds. The bundle block has no item: pipes are placed into it. */
public final class ModItems {
    /** One item per pipe type and tier. The untiered ME pipes have a single entry, under iron. */
    private static final Map<PipeType, Map<Tier, Supplier<PipeItem>>> PIPES = new EnumMap<>(PipeType.class);

    /** Installs into the pipe nearest the crosshair; makes it move faster. */
    public static final Supplier<UpgradeItem> SPEED_UPGRADE = register("speed_upgrade",
            properties -> new UpgradeItem(PipeUpgrades.Kind.SPEED, properties));

    /** Installs into the pipe nearest the crosshair; makes it move more at a time. */
    public static final Supplier<UpgradeItem> CAPACITY_UPGRADE = register("capacity_upgrade",
            properties -> new UpgradeItem(PipeUpgrades.Kind.CAPACITY, properties));

    /** Installs into one pipe at one face; only lets chosen items or fluids through that face. */
    public static final Supplier<EndpointUpgradeItem> FILTER_UPGRADE = register("filter_upgrade",
            properties -> new EndpointUpgradeItem(EndpointSettings.Upgrade.FILTER, properties));

    /** Installs into one pipe at one face; faces with a higher priority are filled first. */
    public static final Supplier<EndpointUpgradeItem> PRIORITY_UPGRADE = register("priority_upgrade",
            properties -> new EndpointUpgradeItem(EndpointSettings.Upgrade.PRIORITY, properties));

    /** Pipe Wrenches from older worlds turn into the Pipe Tool; there is no other way to get one. */
    public static final Supplier<OldWrenchItem> OLD_WRENCH = register("pipe_wrench",
            properties -> new OldWrenchItem(properties.stacksTo(1)));

    /** The Pipe Tool. It keeps the id of the Conduit Tool it grew out of, so tools in older worlds carry on. */
    public static final Supplier<PipeToolItem> PIPE_TOOL = register("conduit_tool",
            properties -> new PipeToolItem(properties.stacksTo(1)));

    static {
        for (PipeType type : PipeType.values()) {
            Map<Tier, Supplier<PipeItem>> byTier = new EnumMap<>(Tier.class);
            if (PipeTiers.isTiered(type)) {
                for (Tier tier : Tier.values()) {
                    byTier.put(tier, registerPipe(tier.id() + "_" + type.id() + "_pipe", type, tier));
                }
            } else {
                byTier.put(Tier.IRON, registerPipe(type.id() + "_pipe", type, Tier.IRON));
            }
            PIPES.put(type, byTier);
        }
    }

    private ModItems() {
    }

    private static Supplier<PipeItem> registerPipe(String id, PipeType type, Tier tier) {
        return register(id, properties -> new PipeItem(type, tier, properties));
    }

    /**
     * The item that places one kind of pipe at one tier. The tier is ignored for ME and dense ME
     * pipes, which do not come in tiers.
     */
    public static Supplier<PipeItem> pipe(PipeType type, Tier tier) {
        Map<Tier, Supplier<PipeItem>> byTier = PIPES.get(type);
        return PipeTiers.isTiered(type) ? byTier.get(tier) : byTier.get(Tier.IRON);
    }

    private static <T extends Item> Supplier<T> register(String name, Function<Item.Properties, T> item) {
        return BarelyCoreRegistrations.register(BarelyPipes.MODID, Registries.ITEM, name, id -> item.apply(Props.item(id)));
    }

    /** Registers everything above; call once while the mod is being constructed. */
    public static void init() {
    }
}
