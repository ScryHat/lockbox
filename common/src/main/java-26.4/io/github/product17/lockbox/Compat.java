package io.github.product17.lockbox;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Minecraft 26.4 APIs that other lines spell differently. */
final class Compat {
    static Predicate<CommandSourceStack> gamemaster() {
        return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
    }

    static void hurtAndBreak(ItemStack stack, int wear, ServerLevel level, ServerPlayer player, Consumer<ItemStack> broken) {
        stack.hurtAndBreak(wear, level, player, broken);
    }

    static void onBroken(Player player, ItemStack item, EquipmentSlot slot) {
        player.onEquippedItemBroken(item, slot);
    }

    private Compat() {}
}
