package io.github.product17.lockbox.client;

import io.github.product17.lockbox.LockpickingSettings.Difficulty;

public interface PadlockState {
    Difficulty lockbox$padlock();
    void lockbox$setPadlock(Difficulty tier);
}
