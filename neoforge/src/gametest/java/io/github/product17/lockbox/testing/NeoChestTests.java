package io.github.product17.lockbox.testing;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@Mod("lockbox_tests")
public final class NeoChestTests {
    public NeoChestTests(IEventBus bus) {
        var functions = DeferredRegister.create(Registries.TEST_FUNCTION, "lockbox_tests");
        var chest = functions.register("chests", () -> NeoChestTests::chests);
        functions.register(bus);
        bus.addListener((RegisterGameTestsEvent event) -> {
            var environment = event.registerEnvironment(Identifier.parse("lockbox_tests:empty"));
            event.registerTest(Identifier.parse("lockbox_tests:chests"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, chest.getId()),
                    new TestData<>(environment, Identifier.parse("lockbox_tests:room"), 40, 0, true)));
        });
    }

    private static void chests(GameTestHelper helper) {
        ChestTests.run(helper, pos -> {
            var storage = helper.getLevel().getCapability(Capabilities.Item.BLOCK, pos, Direction.DOWN);
            return expected -> {
                if (expected == 0) {
                    var chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(pos);
                    chest.setItem(0, ItemStack.EMPTY, true);
                }
                try (var tx = Transaction.openRoot()) {
                    helper.assertTrue(storage.extract(ItemResource.of(Items.DIAMOND), 1, tx) == expected, "NeoForge extract");
                    helper.assertTrue(storage.insert(ItemResource.of(Items.GOLD_INGOT), 1, tx) == expected, "NeoForge insert");
                    tx.commit();
                }
            };
        });
    }
}
