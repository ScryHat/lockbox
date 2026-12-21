package io.github.product17.lockbox;

import io.github.product17.lockbox.client.LockScreen;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

final class LockboxNeoClient {
    static void receive(PuzzleState state) {
        LockScreen.receive(state, ClientPacketDistributor::sendToServer);
    }
}
