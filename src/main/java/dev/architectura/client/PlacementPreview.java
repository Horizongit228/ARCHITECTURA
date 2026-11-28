package dev.architectura.client;
import dev.architectura.Architectura;
import dev.architectura.FrameItem;
import dev.architectura.ArchitecturalBlockItem;
import dev.architectura.SpatialJoinBlock;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.shape.VoxelShapes;
import dev.architectura.ArchitecturalBlock;
import dev.architectura.ConstructorEntity;
import dev.architectura.BuildingControls;
import dev.architectura.Blueprints;
import dev.architectura.UniversalGeometry;
import dev.architectura.UniversalLinks;
import dev.architectura.UniversalPlacement;
import net.minecraft.util.ActionResult;
import net.minecraft.util.TypedActionResult;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screen.Screen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import org.lwjgl.glfw.GLFW;

final class PlacementPreview {
    private static int mode=1;
    static void init(){
        WorldRenderEvents.BLOCK_OUTLINE.register((context,outline)->{
            if(context.matrixStack()==null||context.consumers()==null)return true;
            if(!(context.world().getBlockEntity(outline.blockPos()) instanceof ConstructorEntity e))return true;
            var faces=e.smoothFaces();if(faces.isEmpty())return true;
            var q=outline.blockPos();
            drawSmoothOutline(context.matrixStack(),context.consumers().getBuffer(RenderLayer.getLines()),faces,
                q.getX()-outline.cameraX(),q.getY()-outline.cameraY(),q.getZ()-outline.cameraZ(),0,0,0,.4f);
            return false;
        });
        var toggle=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.preview",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_G,"category.architectura"));
        var editor=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.constructor",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_K,"category.architectura"));
        var rotate=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.rotate",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_R,"category.architectura"));
        var align=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.align",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_P,"category.architectura"));
        var copy=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.blueprint_copy",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_B,"category.architectura"));
        var paste=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.blueprint_paste",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_V,"category.architectura"));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(copy.wasPressed())blueprint(client,false);
            while(paste.wasPressed())blueprint(client,true);
            while(rotate.wasPressed()){
                if(client.player==null||client.world==null||client.currentScreen!=null)continue;
                var player=client.player;var c=BuildingControls.choice(player);
                if(player.getMainHandStack().getItem() instanceof ArchitecturalBlockItem||player.getMainHandStack().getItem() instanceof FrameItem){
                    int facing=c.facing();
                    if(facing<0){
                        facing=BuildingControls.index(player.getMainHandStack().getItem() instanceof FrameItem?player.getHorizontalFacing():player.getHorizontalFacing().getOpposite());
                        if(player.getMainHandStack().getItem() instanceof ArchitecturalBlockItem item&&client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK){
                            var ctx=item.getPlacementContext(new ItemPlacementContext(player,Hand.MAIN_HAND,player.getMainHandStack(),hit));
                            var plan=ctx==null?null:item.plan(ctx);
                            if(plan!=null)facing=BuildingControls.index(plan.state().get(ArchitecturalBlock.FACING));
                        }
                    }
                    int next=Screen.hasControlDown()?-1:Math.floorMod(facing+(Screen.hasShiftDown()?-1:1),4);
                    change(client,new BuildingControls.Choice(next,c.alignment()));
                    player.sendMessage(Text.translatable(next<0?"message.architectura.rotation_auto":"message.architectura.rotation_"+next),true);
                }else if(player.getMainHandStack().isEmpty()&&client.crosshairTarget instanceof BlockHitResult hit
                    &&hit.getType()==HitResult.Type.BLOCK&&ClientPlayNetworking.canSend(BuildingControls.Rotate.ID))
                    ClientPlayNetworking.send(new BuildingControls.Rotate(hit.getBlockPos(),Screen.hasShiftDown()));
            }
            while(align.wasPressed()){
                if(client.player==null||client.currentScreen!=null)continue;
                if(!(client.player.getMainHandStack().getItem() instanceof ArchitecturalBlockItem)&&!(client.player.getMainHandStack().getItem() instanceof FrameItem))continue;
                var c=BuildingControls.choice(client.player);
                int next=Screen.hasControlDown()?0:Math.floorMod(c.alignment()+(Screen.hasShiftDown()?-1:1),6);
                change(client,new BuildingControls.Choice(c.facing(),next));
                client.player.sendMessage(Text.translatable("message.architectura.align_"+next),true);
            }
            while(toggle.wasPressed()){
                mode=(mode+1)%3;if(client.player!=null)client.player.sendMessage(Text.translatable("message.architectura.preview_"+mode),true);
            }
            while(editor.wasPressed()){
                if(client.player!=null&&client.player.isCreative()&&client.world!=null&&client.currentScreen==null
                    &&client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
                    &&client.world.getBlockEntity(hit.getBlockPos()) instanceof ConstructorEntity cell&&!cell.isFrame())
                    client.setScreen(new ConstructorScreen(cell));
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(PlacementPreview::render);
    }
    private static void blueprint(MinecraftClient client,boolean paste){
        if(client.player!=null&&client.player.isCreative()&&client.currentScreen==null
            &&client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
            &&ClientPlayNetworking.canSend(Blueprints.Command.ID))
            ClientPlayNetworking.send(new Blueprints.Command(hit.getBlockPos(),paste));
    }
    private static void change(MinecraftClient client,BuildingControls.Choice c){
        BuildingControls.set(client.player,c);
        if(ClientPlayNetworking.canSend(BuildingControls.Settings.ID))ClientPlayNetworking.send(new BuildingControls.Settings(c.facing(),c.alignment()));
    }
    private static void render(WorldRenderContext context){
        var client=MinecraftClient.getInstance();
        if(client.world==null){lastKey=null;cachedPlan=null;cachedSolidFaces=null;cachedGlassFaces=null;return;}
        if(mode==0||client.player==null||client.currentScreen!=null
            ||context.matrixStack()==null||context.consumers()==null
            ||!(client.crosshairTarget instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var stack=client.player.getMainHandStack();
        BlockPos pos;BlockState state;VoxelShape shape;boolean allowed;
        if(stack.getItem() instanceof FrameItem frame){renderFrame(context,client,hit,frame);return;}
        if(!(stack.getItem() instanceof ArchitecturalBlockItem item))return;
        var placement=item.getPlacementContext(new ItemPlacementContext(client.player,Hand.MAIN_HAND,stack,hit));
        if(placement==null)return;
        var plan=item.plan(placement);if(plan==null)return;
        pos=plan.pos();state=plan.state();shape=plan.geometry().shape();allowed=plan.allowed();
        double px=plan.geometry().x(),py=0,pz=plan.geometry().z();float scale=1;
        var cam=context.camera().getPos();var matrices=context.matrixStack();var consumers=context.consumers();
        double x=pos.getX()-cam.x,y=pos.getY()-cam.y,z=pos.getZ()-cam.z;
        if(mode==2&&allowed){
            matrices.push();matrices.translate(x+px,y+py,z+pz);matrices.scale(scale,scale,scale);
            client.getBlockRenderManager().renderBlockAsEntity(state,matrices,consumers,WorldRenderer.getLightmapCoordinates(client.world,pos),OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
        var lines=consumers.getBuffer(RenderLayer.getLines());
        float r=allowed?.25f:1f,g=allowed?1f:.22f,b=allowed?.65f:.15f;
        if(state.getBlock() instanceof SpatialJoinBlock diagonal&&diagonal.straightDiagonal(state)){
            // Wireframe of the actual rotated panel, not the stair-step
            // collision approximation. Same dimensions as spatial_model.
            double half=Math.sqrt(2)/2, w=diagonal.diagonalWidth()/2;
            matrices.push();
            matrices.translate(x+px+.5*scale,y+py,z+pz+.5*scale);
            matrices.scale(scale,scale,scale);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(diagonal.negativeDiagonal(state)?45:-45));
            WorldRenderer.drawShapeOutline(matrices,lines,VoxelShapes.cuboid(-half,0,-w,half,diagonal.diagonalHeight(),w),0,0,0,r,g,b,.85f,false);
            matrices.pop();
        }else WorldRenderer.drawShapeOutline(matrices,lines,shape,x,y,z,r,g,b,.85f,false);
    }
    private record PreviewKey(net.minecraft.world.World world,BlockPos pos,UniversalGeometry.Spec spec,long tick){}
    private static PreviewKey lastKey;
    private static UniversalPlacement.Plan cachedPlan;
    private static java.util.List<dev.architectura.SmoothGeometry.Face> cachedSmooth=java.util.List.of();
    private static java.util.List<dev.architectura.GridGeometry.Face> cachedSolidFaces,cachedGlassFaces;
    private static void renderFrame(WorldRenderContext context,MinecraftClient client,BlockHitResult hit,FrameItem frame){
        var pos=hit.getBlockPos().offset(hit.getSide());var spec=frame.spec(client.player);
        var key=new PreviewKey(client.world,pos,spec,client.world.getTime());
        if(!key.equals(lastKey)){
            lastKey=key;cachedPlan=UniversalPlacement.calculate(client.world,pos,spec);
            cachedSmooth=dev.architectura.SmoothGeometry.mesh(spec,cachedPlan.mesh(),UniversalLinks.neighbors(client.world,pos));
            cachedSolidFaces=dev.architectura.GridGeometry.faces(cachedPlan.mesh().solid());
            cachedGlassFaces=dev.architectura.GridGeometry.faces(cachedPlan.mesh().glass());
        }
        boolean allowed=!client.player.isSpectator()&&UniversalPlacement.allowed(client.world,client.player,pos,cachedPlan,false);
        var cam=context.camera().getPos();var m=context.matrixStack();var consumers=context.consumers();
        double x=pos.getX()-cam.x,y=pos.getY()-cam.y,z=pos.getZ()-cam.z;
        if(mode==2&&allowed){m.push();m.translate(x,y,z);
            ConstructorRenderer.renderFramePreview(cachedSolidFaces,cachedGlassFaces,cachedSmooth,m,consumers,WorldRenderer.getLightmapCoordinates(client.world,pos),OverlayTexture.DEFAULT_UV);
            m.pop();}
        var lines=consumers.getBuffer(RenderLayer.getLines());
        if(!cachedSmooth.isEmpty())drawSmoothOutline(m,lines,cachedSmooth,x,y,z,allowed?.25f:1f,allowed?1f:.22f,allowed?.65f:.15f,.85f);
        else WorldRenderer.drawShapeOutline(m,lines,cachedPlan.shape(),x,y,z,allowed?.25f:1f,allowed?1f:.22f,allowed?.65f:.15f,.85f,false);
        if(allowed)for(var change:cachedPlan.changes()){
            var q=change.pos();
            WorldRenderer.drawShapeOutline(m,lines,change.shape(),q.getX()-cam.x,q.getY()-cam.y,q.getZ()-cam.z,.25f,.75f,1f,.55f,false);
        }
    }

    private record EdgeKey(long ax,long ay,long az,long bx,long by,long bz){}
    private static void drawSmoothOutline(net.minecraft.client.util.math.MatrixStack matrices,net.minecraft.client.render.VertexConsumer lines,
        java.util.List<dev.architectura.SmoothGeometry.Face> faces,double x,double y,double z,float r,float g,float b,float alpha){
        var entry=matrices.peek();
        java.util.Set<EdgeKey> seen=new java.util.HashSet<>();
        for(var face:faces){
            // The top/bottom may be tessellated into strips. Draw only the
            // real exterior side/slope edges, never the tessellation seams.
            if(Math.abs(face.normal().y())>1-1e-8)continue;
            var points=face.points();
            for(int i=0;i<points.size();i++){
                var a=points.get(i);var c=points.get((i+1)%points.size());
                long ax=Math.round(a.x()*1e7),ay=Math.round(a.y()*1e7),az=Math.round(a.z()*1e7);
                long bx=Math.round(c.x()*1e7),by=Math.round(c.y()*1e7),bz=Math.round(c.z()*1e7);
                var key=ax<bx||ax==bx&&(ay<by||ay==by&&az<=bz)?new EdgeKey(ax,ay,az,bx,by,bz):new EdgeKey(bx,by,bz,ax,ay,az);
                if(!seen.add(key))continue;
                double dx=c.x()-a.x(),dy=c.y()-a.y(),dz=c.z()-a.z(),len=Math.sqrt(dx*dx+dy*dy+dz*dz);
                if(len<1e-8)continue;
                float nx=(float)(dx/len),ny=(float)(dy/len),nz=(float)(dz/len);
                for(var v:java.util.List.of(a,c))
                    lines.vertex(entry.getPositionMatrix(),(float)(v.x()+x),(float)(v.y()+y),(float)(v.z()+z)).color(r,g,b,alpha).normal(entry,nx,ny,nz);
            }
        }
    }
}
