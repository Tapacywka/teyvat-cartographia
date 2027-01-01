package net.tapacywka.teyvatcartographia.fabric.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.tapacywka.teyvatcartographia.hud.WorldMarkerLayer;
import net.tapacywka.teyvatcartographia.version.Game;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draw after the entire level (including improved transparency), before the 3D HUD, as on NeoForge. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "renderLevel()V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Z"
            + "Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Z)V",
            shift = At.Shift.AFTER), remap = false, require = 1)
    private void teyvatcartographia$afterLevel(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        WorldMarkerLayer.afterLevel(Game.renderState().levelRenderState.cameraRenderState.viewRotationMatrix,
                Game.camera(), mc.getDeltaTracker());
    }
}
