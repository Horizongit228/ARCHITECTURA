package dev.architectura.client;
import dev.architectura.MultipartEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;

public final class MultipartRenderer implements BlockEntityRenderer<MultipartEntity> {
    private final BlockRenderManager models;
    public MultipartRenderer(BlockEntityRendererFactory.Context context) { models=context.getRenderManager(); }
    @Override public void render(MultipartEntity entity,float tickDelta,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay) {
        for(var part:entity.parts()) {
            matrices.push();
            matrices.translate(part.x()/16.0,part.y()/16.0,part.z()/16.0);
            float s=part.size()/16f;
            matrices.scale(s,s,s);
            models.renderBlockAsEntity(part.state(),matrices,consumers,light,overlay);
            matrices.pop();
        }
    }
}
