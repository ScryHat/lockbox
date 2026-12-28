package io.github.product17.lockbox.testing;

import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;

/** Test helpers that Minecraft 26.1 lacks or keeps elsewhere. */
final class TestHelpers {
    static ServerPlayer mockPlayer(GameTestHelper helper, GameType mode) {
        return (ServerPlayer) helper.makeMockServerPlayer(mode);
    }

    static LockCode vanillaLock(Item key) {
        return new LockCode(ItemPredicate.Builder.item().of(BuiltInRegistries.ITEM, key).build());
    }

    private TestHelpers() {}
}
