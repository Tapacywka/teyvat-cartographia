package net.tapacywka.teyvatcartographia.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.tapacywka.teyvatcartographia.version.Gpu;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

/** A pipeline can be built and checked without creating a graphics device. */
class RenderPipelineTest {
    @Test
    void guiAndMapEdgesMatchTheirVertexBuffers() {
        assertSame(DefaultVertexFormat.POSITION_COLOR, Gpu.format(Pipelines.COLOR));
        assertSame(DefaultVertexFormat.POSITION_COLOR, Gpu.format(Pipelines.COLOR_ADD));
        assertSame(DefaultVertexFormat.POSITION_TEX_COLOR, Gpu.format(Pipelines.TEX));
        assertSame(DefaultVertexFormat.POSITION_TEX_COLOR, Gpu.format(Pipelines.TEX_PREMULTIPLIED));
        assertSame(DefaultVertexFormat.POSITION_TEX_COLOR, Gpu.format(EdgeShader.PIPELINE));
    }

    @Test
    void markerBeamsAndPathsUseColouredVertices() {
        for (var pipeline : WorldGlow.ALL) {
            assertSame(DefaultVertexFormat.POSITION_COLOR, Gpu.format(pipeline));
        }
    }
}
