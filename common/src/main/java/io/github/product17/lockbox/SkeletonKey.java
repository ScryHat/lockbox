package io.github.product17.lockbox;

import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.minecraft.world.item.Item;

import java.util.Locale;

public final class SkeletonKey extends Item {
    private final Difficulty tier;

    public SkeletonKey(Properties properties, Difficulty tier) {
        super(properties);
        this.tier = tier;
    }

    public static String name(Difficulty tier) {
        return tier.name().toLowerCase(Locale.ROOT) + "_skeleton_key";
    }

    public boolean opens(Difficulty lock) {
        return tier.compareTo(lock) >= 0;
    }
}
