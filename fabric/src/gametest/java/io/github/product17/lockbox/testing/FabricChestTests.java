package io.github.product17.lockbox.testing;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

public final class FabricChestTests {
    @GameTest(structure = "lockbox_tests:room")
    public void chests(GameTestHelper helper) {
        ChestTests.run(helper, pos -> {
            var storage = ItemStorage.SIDED.find(helper.getLevel(), pos, Direction.DOWN);
            return expected -> {
                try (var tx = Transaction.openOuter()) {
                    helper.assertTrue(storage.extract(ItemVariant.of(Items.DIAMOND), 1, tx) == expected, "Fabric extract");
                    helper.assertTrue(storage.insert(ItemVariant.of(Items.GOLD_INGOT), 1, tx) == expected, "Fabric insert");
                    tx.commit();
                }
            };
        });
    }
}
