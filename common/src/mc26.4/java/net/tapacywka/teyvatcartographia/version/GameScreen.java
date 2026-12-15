package net.tapacywka.teyvatcartographia.version;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Keep the screen's pointer and frame time explicit across versions. */
public abstract class GameScreen extends Screen {
    protected GameScreen(Component title) {
        super(title);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g) {
        extractRenderState(g, g.mouseX(), g.mouseY(), g.partialTicks());
    }

    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractRenderState(g);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor g) {
        extractBackground(g, g.mouseX(), g.mouseY(), g.partialTicks());
    }

    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractBackground(g);
    }
}
