package net.tapacywka.teyvatcartographia.version;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Keep the screen's pointer and frame time explicit across versions. */
public abstract class GameScreen extends Screen {
    protected GameScreen(Component title) {
        super(title);
    }
}
