package io.github.product17.lockbox.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minecraft 26.1 to 26.3's drawing entry point, which other lines declare differently. */
abstract class CompatScreen extends Screen {
    protected CompatScreen(Component title) { super(title); }

    protected abstract void extract(GuiGraphicsExtractor g, int mouseX, int mouseY);

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extract(g, mouseX, mouseY);
    }
}
