package com.itmecasey.barelypipes.dev;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import com.itmecasey.barelypipes.BarelyPipes;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Development hooks: the test tank and the headless self test. Only built with -PdevTools; the main class finds this class by name. */
public final class DevHooks {
    public static final Supplier<TestTankBlock> TEST_TANK = BarelyCoreRegistrations.register(BarelyPipes.MODID, Registries.BLOCK,
            "test_tank", id -> new TestTankBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).strength(1.0F)));
    public static final Supplier<BlockEntityType<TestTankBlockEntity>> TEST_TANK_ENTITY = BarelyCoreRegistrations.register(
            BarelyPipes.MODID, Registries.BLOCK_ENTITY_TYPE, "test_tank",
            id -> BarelyCoreRegistrations.blockEntityType(TestTankBlockEntity::new, TEST_TANK.get()));

    private DevHooks() {
    }

    /** Called by the main class through reflection when the dev system property is set. */
    public static void install(boolean client) {
        BarelyCoreRegistrations.register(BarelyPipes.MODID, Registries.ITEM, "test_tank", id -> new BlockItem(TEST_TANK.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
        BarelyCoreStorages.exposeFluids(TEST_TANK_ENTITY, (tank, side) -> tank.tank());
        BarelyCoreStorages.exposeEnergy(TEST_TANK_ENTITY, (tank, side) -> tank.energy());
        if (client && System.getenv("BARELYPIPES_SHOTS") != null) {
            ClientHooks.install();
        }
        if (SelfTest.requested()) {
            BarelyCoreEvents.serverStarted(SelfTest::start);
            BarelyCoreEvents.serverTick(server -> SelfTest.onServerTick());
        }
    }

    /** Client-only, kept apart so a dedicated server never loads client classes. */
    private static final class ClientHooks {
        static void install() {
            BarelyCoreClient.tick(client -> ShotTour.tick());
        }
    }
}
