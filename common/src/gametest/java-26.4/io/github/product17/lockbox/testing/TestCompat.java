package io.github.product17.lockbox.testing;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/** Minecraft 26.4 APIs that other lines spell differently. */
final class TestCompat {
    static CommandSourceStack source(ServerLevel level) {
        return level.getServer().createCommandSourceStack(level);
    }

    /** A structure template holding only the block at pos. */
    static StructureTemplate template(ServerLevel level, BlockPos pos) {
        return StructureTemplate.createFromWorld(level, pos, new Vec3i(1, 1, 1), "Lockbox", false, List.of());
    }

    private TestCompat() {}
}
