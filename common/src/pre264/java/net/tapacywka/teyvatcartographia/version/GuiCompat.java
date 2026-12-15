package net.tapacywka.teyvatcartographia.version;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;

/** The game's GUI pipeline wrappers and input signatures. */
public final class GuiCompat {
    private GuiCompat() {}

    public static void extract(EditBox box, GuiGraphicsExtractor g, int x, int y) {
        box.extractRenderState(g, x, y, 0);
    }

    public static KeyEvent key(int key, int scan, int mods) {
        return new KeyEvent(key, scan, mods);
    }

    public static RenderPipeline.Snippet snippet(boolean textured) {
        return textured ? RenderPipelines.GUI_TEXTURED_SNIPPET : RenderPipelines.GUI_SNIPPET;
    }

    public interface Element extends GuiElementRenderState {
        RenderPipeline renderPipeline();

        @Override
        default RenderPipeline pipeline() {
            return renderPipeline();
        }
    }

    public static RenderPipeline unwrap(RenderPipeline pipeline) {
        return pipeline;
    }
}
