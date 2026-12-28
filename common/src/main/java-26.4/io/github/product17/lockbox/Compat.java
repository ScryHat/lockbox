package io.github.product17.lockbox;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;

import java.util.function.Predicate;

/** Minecraft 26.4 APIs that other lines spell differently. */
final class Compat {
    static Predicate<CommandSourceStack> gamemaster() {
        return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
    }

    private Compat() {}
}
