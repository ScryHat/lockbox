package io.github.product17.lockbox;

import io.github.product17.lockbox.client.LockScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class LockboxFabricClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(PuzzleState.TYPE, (state, context) ->
                context.client().execute(() -> LockScreen.receive(state, ClientPlayNetworking::send)));
        ClientPlayNetworking.registerGlobalReceiver(PuzzleState.Risky.TYPE, (packet, context) ->
                context.client().execute(() -> LockScreen.receive(packet.state(), ClientPlayNetworking::send)));
    }
}
