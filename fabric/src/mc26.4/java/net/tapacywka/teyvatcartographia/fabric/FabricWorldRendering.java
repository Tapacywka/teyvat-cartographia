package net.tapacywka.teyvatcartographia.fabric;

/** On 26.4 the world marker is drawn by GameRendererMixin, not inside Fabric's main render pass. */
final class FabricWorldRendering {
    private FabricWorldRendering() {}

    static void register() {
        // END_MAIN comes inside the open render pass, where nothing can be uploaded; AFTER_RENDER_PASS comes before improved transparency.
    }
}
