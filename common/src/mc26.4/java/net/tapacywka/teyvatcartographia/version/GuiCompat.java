package net.tapacywka.teyvatcartographia.version;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;

import java.util.IdentityHashMap;
import java.util.Map;

/** The game's GUI pipeline wrappers and input signatures. */
public final class GuiCompat {
    private GuiCompat() {}

    public static void extract(EditBox box, GuiGraphicsExtractor g, int x, int y) {
        box.extractRenderState(g);
    }

    public static KeyEvent key(int key, int scan, int mods) {
        return new KeyEvent(key, scan, mods, false);
    }

    public static RenderPipeline.Snippet snippet(boolean textured) {
        String shader = textured ? "core/position_tex_color" : "core/gui";
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withVertexShader(shader).withFragmentShader(shader)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
        if (textured) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        return builder.buildSnippet();
    }

    // One wrapper per pipeline so that the GUI can still batch adjacent elements.
    private static final Map<RenderPipeline, GuiPipeline> WRAPPERS = new IdentityHashMap<>();

    public interface Element extends GuiElementRenderState {
        RenderPipeline renderPipeline();

        @Override
        default GuiPipeline pipeline() {
            return WRAPPERS.computeIfAbsent(renderPipeline(), p -> GuiPipeline.of(() -> p));
        }
    }

    public static RenderPipeline unwrap(GuiPipeline pipeline) {
        return pipeline.pipeline();
    }
}
