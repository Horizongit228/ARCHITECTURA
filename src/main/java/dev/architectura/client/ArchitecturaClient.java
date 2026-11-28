package dev.architectura.client;
import dev.architectura.Architectura;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.render.RenderLayer;
import dev.architectura.WindowJoinBlock;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
public final class ArchitecturaClient implements ClientModInitializer {
    @Override public void onInitializeClient() { BlockEntityRendererRegistry.register(Architectura.CELL_TYPE,MultipartRenderer::new);
        BlockEntityRendererRegistry.register(Architectura.CONSTRUCTOR_TYPE,ConstructorRenderer::new);
        BlockEntityRendererRegistry.register(Architectura.POSITIONED_TYPE,PositionedRenderer::new);
        PlacementPreview.init();
        for(var block:Architectura.BLOCKS.values())if(block instanceof WindowJoinBlock)BlockRenderLayerMap.INSTANCE.putBlock(block,RenderLayer.getCutout()); }
}
