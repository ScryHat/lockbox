package io.github.product17.lockbox;

import io.github.product17.lockbox.LockpickingSettings.Difficulty;

public interface ChestLock {
    String lockbox$tier();
    void lockbox$setTier(String tier);
    LockJams lockbox$jams();
    Difficulty lockbox$appearance();
    boolean lockbox$blocked();
}
