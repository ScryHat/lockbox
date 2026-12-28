package io.github.product17.lockbox;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import java.util.function.Predicate;

/** Minecraft 26.1 to 26.3 APIs that other lines spell differently. */
final class Compat {
    static Predicate<CommandSourceStack> gamemaster() {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    private Compat() {}
}
