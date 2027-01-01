package net.tapacywka.teyvatcartographia.fabric;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.tapacywka.teyvatcartographia.hud.WorldMarkerLayer;
import net.tapacywka.teyvatcartographia.version.Game;

/** The world marker's drawing hook on the games before 26.4. */
final class FabricWorldRendering {
    private FabricWorldRendering() {}

    static void register() {
        LevelRenderEvents.END_MAIN.register(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            WorldMarkerLayer.afterLevel(ctx.levelState().cameraRenderState.viewRotationMatrix, Game.camera(), mc.getDeltaTracker());
        });
    }
}
