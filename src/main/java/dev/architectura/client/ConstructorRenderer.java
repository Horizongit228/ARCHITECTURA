package dev.architectura.client;
import dev.architectura.ConstructorEntity;
import dev.architectura.GridGeometry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.texture.Sprite;
import net.minecraft.block.Block;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.util.math.MatrixStack;

/** Texture projection in cell coordinates: no stretching on small faces. */
public final class ConstructorRenderer implements BlockEntityRenderer<ConstructorEntity>{
    public ConstructorRenderer(BlockEntityRendererFactory.Context context){}
    @Override public void render(ConstructorEntity entity,float tickDelta,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        var material=entity.materialBlock();
        Surface[] surfaces=surfaces(material,entity);
        for(GridGeometry.Face face:entity.faces())if(!covered(entity,face,false)){
            Surface s=surfaces[side(face.axis(),face.sign()).ordinal()];
            draw(face,matrices.peek(),consumers.getBuffer(s.layer()),s.sprite(),light,overlay,s.color());
        }
        if(!entity.glassFaces().isEmpty()){
            var glass=new net.minecraft.block.Block[]{net.minecraft.block.Blocks.GLASS,net.minecraft.block.Blocks.BLUE_STAINED_GLASS,net.minecraft.block.Blocks.RED_STAINED_GLASS,net.minecraft.block.Blocks.GREEN_STAINED_GLASS,net.minecraft.block.Blocks.YELLOW_STAINED_GLASS}[entity.glassColor()];
            Sprite pane=MinecraftClient.getInstance().getBlockRenderManager().getModel(glass.getDefaultState()).getParticleSprite();
            var translucent=consumers.getBuffer(RenderLayer.getEntityTranslucent(pane.getAtlasId()));
            for(GridGeometry.Face face:entity.glassFaces())if(!covered(entity,face,true))draw(face,matrices.peek(),translucent,pane,light,overlay);
        }
    }
    public static void renderMesh(java.util.List<GridGeometry.Face> solidFaces,java.util.List<GridGeometry.Face> glassFaces,net.minecraft.block.Block material,int color,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        Sprite sprite=MinecraftClient.getInstance().getBlockRenderManager().getModel(material.getDefaultState()).getParticleSprite();
        var out=consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(sprite.getAtlasId()));
        for(var face:solidFaces)draw(face,matrices.peek(),out,sprite,light,overlay);
        if(!glassFaces.isEmpty()){
            var block=new net.minecraft.block.Block[]{net.minecraft.block.Blocks.GLASS,net.minecraft.block.Blocks.BLUE_STAINED_GLASS,net.minecraft.block.Blocks.RED_STAINED_GLASS,net.minecraft.block.Blocks.GREEN_STAINED_GLASS,net.minecraft.block.Blocks.YELLOW_STAINED_GLASS}[color];
            var pane=MinecraftClient.getInstance().getBlockRenderManager().getModel(block.getDefaultState()).getParticleSprite();
            var glass=consumers.getBuffer(RenderLayer.getEntityTranslucent(pane.getAtlasId()));
            for(var face:glassFaces)draw(face,matrices.peek(),glass,pane,light,overlay);
        }
    }
    private record Surface(Sprite sprite,RenderLayer layer,int color){}
    private static Direction side(int axis,int sign){return axis==0?(sign>0?Direction.EAST:Direction.WEST):axis==1?(sign>0?Direction.UP:Direction.DOWN):(sign>0?Direction.SOUTH:Direction.NORTH);}
    private static Surface[] surfaces(Block block,ConstructorEntity entity){
        var client=MinecraftClient.getInstance();var state=block.getDefaultState();
        var model=client.getBlockRenderManager().getModel(state);
        var out=new Surface[6];
        for(Direction dir:Direction.values()){
            var quads=model.getQuads(state,dir,Random.create(42));
            if(quads.isEmpty())quads=model.getQuads(state,null,Random.create(42)).stream().filter(q->q.getFace()==dir).toList();
            var quad=quads.isEmpty()?null:quads.get(0);
            Sprite sprite=quad==null?model.getParticleSprite():quad.getSprite();
            int color=quad!=null&&quad.hasColor()?client.getBlockColors().getColor(state,entity.getWorld(),entity.getPos(),quad.getColorIndex()):0xffffff;
            var layer=RenderLayers.getBlockLayer(state)==RenderLayer.getTranslucent()?RenderLayer.getEntityTranslucent(sprite.getAtlasId()):RenderLayer.getEntityCutoutNoCull(sprite.getAtlasId());
            out[dir.ordinal()]=new Surface(sprite,layer,color);
        }
        return out;
    }
    private static boolean covered(ConstructorEntity entity,GridGeometry.Face face,boolean glass){
        if(entity.getWorld()==null||!(face.sign()<0?face.plane()==0:face.plane()==16))return false;
        int x=face.axis()==0?face.sign():0,y=face.axis()==1?face.sign():0,z=face.axis()==2?face.sign():0;
        if(!(entity.getWorld().getBlockEntity(entity.getPos().add(x,y,z)) instanceof ConstructorEntity neighbor)||(glass?neighbor.glassColor()!=entity.glassColor():!neighbor.material().equals(entity.material())))return false;
        int p=face.sign()>0?0:15;
        for(int u=face.u();u<face.U();u++)for(int v=face.v();v<face.V();v++){
            boolean filled=glass?switch(face.axis()){case 0->neighbor.glassAt(p,u,v);case 1->neighbor.glassAt(u,p,v);default->neighbor.glassAt(u,v,p);}:switch(face.axis()){case 0->neighbor.solidAt(p,u,v);case 1->neighbor.solidAt(u,p,v);default->neighbor.solidAt(u,v,p);};
            if(!filled)return false;
        }
        return true;
    }
    private static void draw(GridGeometry.Face f,MatrixStack.Entry entry,VertexConsumer out,Sprite sprite,int light,int overlay){
        draw(f,entry,out,sprite,light,overlay,0xffffff);
    }
    private static void draw(GridGeometry.Face f,MatrixStack.Entry entry,VertexConsumer out,Sprite sprite,int light,int overlay,int tint){
        float shade=f.axis()==1?(f.sign()>0?1f:.6f):f.axis()==0?.8f:.9f;
        int c=(int)(shade*255);
        float nx=f.axis()==0?f.sign():0,ny=f.axis()==1?f.sign():0,nz=f.axis()==2?f.sign():0;
        int[][] corners={{f.u(),f.v()},{f.U(),f.v()},{f.U(),f.V()},{f.u(),f.V()}};
        // With increasing remaining axes the normal is +X,-Y,+Z.
        boolean reverse=f.sign()!=(f.axis()==1?-1:1);
        for(int i=0;i<4;i++){
            int[] q=corners[reverse?3-i:i];
            float p=f.plane()/16f,u=q[0]/16f,v=q[1]/16f;
            float x=f.axis()==0?p:u, y=f.axis()==0?u:f.axis()==1?p:v, z=f.axis()==2?p:v;
            float texU=f.axis()==0?z:x, texV=f.axis()==1?z:1-y;
            float su=sprite.getMinU()+(sprite.getMaxU()-sprite.getMinU())*texU;
            float sv=sprite.getMinV()+(sprite.getMaxV()-sprite.getMinV())*texV;
            out.vertex(entry.getPositionMatrix(),x,y,z).color((tint>>16&255)*c/255,(tint>>8&255)*c/255,(tint&255)*c/255,255).texture(su,sv).overlay(overlay).light(light).normal(entry,nx,ny,nz);
        }
    }
}
