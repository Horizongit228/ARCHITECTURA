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
        Surface[][] surfaces=entity.isFrame()&&!entity.painted()?frameSurfaces():surfaces(material,entity);
        if(!entity.smoothFaces().isEmpty())drawSmooth(entity.smoothFaces(),surfaces,matrices,consumers,light,overlay);
        else for(GridGeometry.Face face:entity.faces())if(!covered(entity,face,false)){
            var layers=surfaces[side(face.axis(),face.sign()).ordinal()];
            for(int i=0;i<layers.length;i++){var s=layers[i];draw(face,matrices.peek(),consumers.getBuffer(s.layer()),s.sprite(),light,overlay,s.color(),i*.0001f);}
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
    private static Surface[][] frameSurfaces(){
        var sprite=MinecraftClient.getInstance().getSpriteAtlas(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(dev.architectura.Architectura.id("block/frame_surface"));
        Surface[][] out=new Surface[6][];
        java.util.Arrays.fill(out,new Surface[]{new Surface(sprite,RenderLayer.getEntityCutoutNoCull(sprite.getAtlasId()),0xffffff)});
        return out;
    }
    public static void renderFramePreview(java.util.List<GridGeometry.Face> solid,java.util.List<GridGeometry.Face> glass,java.util.List<dev.architectura.SmoothGeometry.Face> smooth,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        var surfaces=frameSurfaces();
        if(!smooth.isEmpty())drawSmooth(smooth,surfaces,matrices,consumers,light,overlay);
        else for(var face:solid){
            var surface=surfaces[side(face.axis(),face.sign()).ordinal()][0];
            draw(face,matrices.peek(),consumers.getBuffer(surface.layer()),surface.sprite(),light,overlay,surface.color());
        }
        if(!glass.isEmpty())renderMesh(java.util.List.of(),glass,net.minecraft.block.Blocks.OAK_PLANKS,0,matrices,consumers,light,overlay);
    }
    private static Surface[][] surfaces(Block block,ConstructorEntity entity){
        var client=MinecraftClient.getInstance();var state=block.getDefaultState();
        var model=client.getBlockRenderManager().getModel(state);
        var out=new Surface[6][];
        for(Direction dir:Direction.values()){
            var quads=new java.util.ArrayList<>(model.getQuads(state,dir,Random.create(42)));
            for(var q:model.getQuads(state,null,Random.create(42)))if(q.getFace()==dir)quads.add(q);
            var layers=new java.util.ArrayList<Surface>();
            // A full-cube grass model has an uncolored side and a tinted
            // cutout overlay. Retain both, in source order.
            for(var q:quads){
                Sprite sprite=q.getSprite();
                int color=q.hasColor()?client.getBlockColors().getColor(state,entity==null?null:entity.getWorld(),entity==null?null:entity.getPos(),q.getColorIndex()):0xffffff;
                var layer=RenderLayers.getBlockLayer(state)==RenderLayer.getTranslucent()?RenderLayer.getEntityTranslucent(sprite.getAtlasId()):RenderLayer.getEntityCutoutNoCull(sprite.getAtlasId());
                var surface=new Surface(sprite,layer,color);
                if(!layers.contains(surface))layers.add(surface);
            }
            if(layers.isEmpty()){var sprite=model.getParticleSprite();layers.add(new Surface(sprite,RenderLayer.getEntityCutoutNoCull(sprite.getAtlasId()),0xffffff));}
            out[dir.ordinal()]=layers.toArray(Surface[]::new);
        }
        return out;
    }
    public static void renderSmooth(java.util.List<dev.architectura.SmoothGeometry.Face> faces,Block block,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        drawSmooth(faces,surfaces(block,null),matrices,consumers,light,overlay);
    }
    private static void drawSmooth(java.util.List<dev.architectura.SmoothGeometry.Face> faces,Surface[][] surfaces,MatrixStack matrices,VertexConsumerProvider consumers,int light,int overlay){
        var entry=matrices.peek();
        for(var face:faces){
            var n=face.normal();double ax=Math.abs(n.x()),ay=Math.abs(n.y()),az=Math.abs(n.z());
            int axis=ay>=ax&&ay>=az?1:ax>=az?0:2;
            int sign=(axis==0?n.x():axis==1?n.y():n.z())>=0?1:-1;
            var layers=surfaces[side(axis,sign).ordinal()];
            for(int layerIndex=0;layerIndex<layers.length;layerIndex++){
            var surface=layers[layerIndex];float bias=layerIndex*.0001f;
            var out=consumers.getBuffer(surface.layer());var points=face.points();
            float shade=(float)(n.y()>=0?(.8*Math.abs(n.x())+.9*Math.abs(n.z())+Math.abs(n.y()))/(ax+ay+az):(.8*ax+.9*az+.6*ay)/(ax+ay+az));
            int c=Math.min(255,(int)(shade*255)),tint=surface.color();var sprite=surface.sprite();
            for(int i=1;i+1<points.size();i++)for(var v:java.util.List.of(points.get(0),points.get(i),points.get(i+1),points.get(i+1))){
                float x=(float)v.x(),y=(float)v.y(),z=(float)v.z();
                float u=axis==0?z:x,w=axis==1?z:1-y;
                out.vertex(entry.getPositionMatrix(),x+bias*(float)n.x(),y+bias*(float)n.y(),z+bias*(float)n.z()).color((tint>>16&255)*c/255,(tint>>8&255)*c/255,(tint&255)*c/255,255)
                    .texture(sprite.getMinU()+(sprite.getMaxU()-sprite.getMinU())*u,sprite.getMinV()+(sprite.getMaxV()-sprite.getMinV())*w)
                    .overlay(overlay).light(light).normal(entry,(float)n.x(),(float)n.y(),(float)n.z());
            }
            }
        }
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
    private static void draw(GridGeometry.Face f,MatrixStack.Entry entry,VertexConsumer out,Sprite sprite,int light,int overlay,int tint){draw(f,entry,out,sprite,light,overlay,tint,0);}
    private static void draw(GridGeometry.Face f,MatrixStack.Entry entry,VertexConsumer out,Sprite sprite,int light,int overlay,int tint,float bias){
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
            out.vertex(entry.getPositionMatrix(),x+nx*bias,y+ny*bias,z+nz*bias).color((tint>>16&255)*c/255,(tint>>8&255)*c/255,(tint&255)*c/255,255).texture(su,sv).overlay(overlay).light(light).normal(entry,nx,ny,nz);
        }
    }
}
