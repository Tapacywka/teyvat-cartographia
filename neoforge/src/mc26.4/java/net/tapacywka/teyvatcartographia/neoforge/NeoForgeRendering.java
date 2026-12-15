package net.tapacywka.teyvatcartographia.neoforge;

import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.tapacywka.teyvatcartographia.TeyvatCartographia;
import net.tapacywka.teyvatcartographia.hud.MinimapLayer;
import net.tapacywka.teyvatcartographia.hud.WorldMarkerLayer;
import net.tapacywka.teyvatcartographia.render.EdgeShader;
import net.tapacywka.teyvatcartographia.render.Pipelines;
import net.tapacywka.teyvatcartographia.render.WorldGlow;

final class NeoForgeRendering {
    private NeoForgeRendering() {}

    static void register(IEventBus modBus) {
        modBus.addListener(NeoForgeRendering::registerLayers);
        modBus.addListener((RegisterRenderPipelinesEvent e) -> {
            Pipelines.ALL.forEach(p -> e.registerStaticPipeline(p, RenderPassLayouts.COLOR_ONLY, RenderPassLayouts.COLOR_DEPTH));
            WorldGlow.ALL.forEach(p -> e.registerStaticPipeline(p, RenderPassLayouts.COLOR_DEPTH));
            if (EdgeShader.wanted()) e.registerStaticPipeline(EdgeShader.PIPELINE, RenderPassLayouts.COLOR_ONLY);
        });
    }

    private static void registerLayers(RegisterHudLayersEvent event) {
        Identifier minimap = Identifier.fromNamespaceAndPath(TeyvatCartographia.MOD_ID, "minimap");
        // Over the game's own HUD layers (chat too), as on 1.21.1; since 26.1 the F3 screen is no layer of NeoForge's and is
        // drawn after them all.
        event.registerAboveAll(minimap, new MinimapLayer()::render);
        // Just under the minimap, which it goes around (and which covers it if they ever meet).
        event.registerBelow(minimap, Identifier.fromNamespaceAndPath(TeyvatCartographia.MOD_ID, "world_marker"), new WorldMarkerLayer()::render);
    }
}
