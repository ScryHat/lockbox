package io.github.product17.lockbox.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** The open screen, which the client keeps in another place since Minecraft 26.2. */
public final class Screens {
    public static Screen current(Minecraft client) {
        return client.gui.screen();
    }

    public static void open(Minecraft client, Screen screen) {
        client.gui.setScreen(screen);
    }

    private Screens() {}
}
