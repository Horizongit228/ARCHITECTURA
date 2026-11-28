package dev.architectura.client;
import dev.architectura.PositionedEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;

public final class PositionedRenderer implements BlockEntityRenderer<PositionedEntity>{
    public PositionedRenderer(BlockEntityRendererFactory.Context context){}
    @Override public void render(PositionedEntity e,float tickDelta,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        if(e.source()==null)return;
        matrices.push();matrices.translate(e.geometry().x(),0,e.geometry().z());
        MinecraftClient.getInstance().getBlockRenderManager().renderBlockAsEntity(e.source(),matrices,consumers,light,overlay);
        matrices.pop();
    }
}
