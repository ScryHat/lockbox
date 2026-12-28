package io.github.product17.lockbox;

import io.github.product17.lockbox.LockpickingSettings.Difficulty;
import net.minecraft.nbt.CompoundTag;

public interface ChestLock {
    /** What clients are told about a lock: its tier's rank from 1, or 0 for none. */
    String APPEARANCE = "lockbox:appearance";

    static void writeAppearance(String lock, CompoundTag tag) {
        for (var tier : Difficulty.values()) {
            if (tier.name().equalsIgnoreCase(lock)) {
                tag.putByte(APPEARANCE, (byte) (tier.ordinal() + 1));
                return;
            }
        }
    }

    String lockbox$tier();
    void lockbox$setTier(String tier);
    LockJams lockbox$jams();
    Difficulty lockbox$appearance();
    boolean lockbox$blocked();
}
