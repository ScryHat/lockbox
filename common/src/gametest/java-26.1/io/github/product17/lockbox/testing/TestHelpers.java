package io.github.product17.lockbox.testing;

import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.criterion.ItemPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;

import java.util.UUID;

/** Test helpers that Minecraft 26.1 lacks or keeps elsewhere. */
final class TestHelpers {
    static ServerPlayer mockPlayer(GameTestHelper helper, GameType mode) {
        // The same as GameTestHelper.makeMockServerPlayer in 26.2.
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "test-mock-player"),
                ClientInformation.createDefault()) {
            @Override public GameType gameMode() { return mode; }
            @Override public boolean isClientAuthoritative() { return false; }
        };
        mode.updatePlayerAbilities(player.getAbilities());
        return player;
    }

    static LockCode vanillaLock(Item key) {
        return new LockCode(ItemPredicate.Builder.item().of(BuiltInRegistries.ITEM, key).build());
    }

    private TestHelpers() {}
}
