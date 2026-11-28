package dev.architectura.client;
import dev.architectura.Architectura;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
public final class ArchitecturaClient implements ClientModInitializer {
    @Override public void onInitializeClient() { BlockEntityRendererRegistry.register(Architectura.CELL_TYPE,MultipartRenderer::new); }
}
