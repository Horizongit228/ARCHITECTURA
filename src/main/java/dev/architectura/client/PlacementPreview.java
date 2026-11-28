package dev.architectura.client;
import dev.architectura.Architectura;
import dev.architectura.ArchitecturalBlockItem;
import dev.architectura.SpatialJoinBlock;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.shape.VoxelShapes;
import dev.architectura.ArchitecturalBlock;
import dev.architectura.ConstructorEntity;
import dev.architectura.BuildingControls;
import dev.architectura.Blueprints;
import dev.architectura.TabletItem;
import dev.architectura.TabletDesign;
import dev.architectura.TabletNetworking;
import dev.architectura.UniversalGeometry;
import dev.architectura.UniversalLinks;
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
        UseItemCallback.EVENT.register((player,world,hand)->{
            var stack=player.getStackInHand(hand);
            if(world.isClient&&hand==Hand.MAIN_HAND&&player.isCreative()&&stack.getItem() instanceof TabletItem){
                MinecraftClient.getInstance().setScreen(new UniversalScreen(stack));return TypedActionResult.success(stack);
            }
            return TypedActionResult.pass(stack);
        });
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            var stack=player.getStackInHand(hand);
            if(world.isClient&&hand==Hand.MAIN_HAND&&player.isCreative()&&player.isSneaking()&&stack.getItem() instanceof TabletItem){
                MinecraftClient.getInstance().setScreen(new UniversalScreen(stack));return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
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
                if(player.getMainHandStack().getItem() instanceof TabletItem){
                    var d=TabletDesign.read(player.getMainHandStack());var s=d.spec();
                    tabletChange(client,d.withSpec(s.rotate(Screen.hasShiftDown()?-1:1)));
                }else if(player.getMainHandStack().getItem() instanceof ArchitecturalBlockItem item){
                    int facing=c.facing();
                    if(facing<0){
                        facing=BuildingControls.index(player.getHorizontalFacing().getOpposite());
                        if(client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK){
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
                if(client.player.getMainHandStack().getItem() instanceof TabletItem){
                    var d=TabletDesign.read(client.player.getMainHandStack());var s=d.spec();
                    int next=Screen.hasControlDown()?0:Math.floorMod(s.align()+(Screen.hasShiftDown()?-1:1),7);
                    tabletChange(client,d.withSpec(new UniversalGeometry.Spec(s.kind(),s.width(),s.height(),s.depth(),s.angle(),next,s.style(),s.auto())));continue;
                }
                if(!(client.player.getMainHandStack().getItem() instanceof ArchitecturalBlockItem))continue;
                var c=BuildingControls.choice(client.player);
                int next=Screen.hasControlDown()?0:Math.floorMod(c.alignment()+(Screen.hasShiftDown()?-1:1),6);
                change(client,new BuildingControls.Choice(c.facing(),next));
                client.player.sendMessage(Text.translatable("message.architectura.align_"+next),true);
            }
            while(toggle.wasPressed()){
                mode=(mode+1)%3;if(client.player!=null)client.player.sendMessage(Text.translatable("message.architectura.preview_"+mode),true);
            }
            while(editor.wasPressed()){
                if(client.player!=null&&client.player.isCreative()&&client.currentScreen==null&&client.player.getMainHandStack().getItem() instanceof TabletItem&&!Screen.hasControlDown()){
                    client.setScreen(new UniversalScreen(client.player.getMainHandStack()));continue;
                }
                if(client.player!=null&&client.player.isCreative()&&client.world!=null&&client.currentScreen==null
                    &&client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
                    &&client.world.getBlockEntity(hit.getBlockPos()) instanceof ConstructorEntity cell)
                    client.setScreen(Screen.hasShiftDown()?new ConstructorScreen(cell):new UniversalScreen(cell));
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(PlacementPreview::render);
    }
    private static void tabletChange(MinecraftClient client,TabletDesign.Design design){
        if(!client.player.isCreative()||!ClientPlayNetworking.canSend(TabletNetworking.Save.ID))return;
        var stack=client.player.getMainHandStack();int slot=TabletDesign.active(stack);
        TabletDesign.save(stack,slot,design);
        ClientPlayNetworking.send(new TabletNetworking.Save(slot,design.spec().data(),design.material(),design.glass()));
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
        if(client.world==null){lastKey=null;cachedMesh=null;cachedShape=null;cachedSolidFaces=null;cachedGlassFaces=null;neighborCache.clear();return;}
        if(mode==0||client.player==null||client.currentScreen!=null
            ||context.matrixStack()==null||context.consumers()==null
            ||!(client.crosshairTarget instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var stack=client.player.getMainHandStack();
        BlockPos pos;BlockState state;VoxelShape shape;boolean allowed;
        if(stack.getItem() instanceof TabletItem){renderTablet(context,client,hit);return;}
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
    private record PreviewKey(net.minecraft.world.World world,BlockPos pos,TabletDesign.Design design,java.util.List<UniversalGeometry.Neighbor> neighbors){}
    private static PreviewKey lastKey;
    private static UniversalGeometry.Mesh cachedMesh;
    private static VoxelShape cachedShape;
    private static java.util.List<dev.architectura.GridGeometry.Face> cachedSolidFaces,cachedGlassFaces;
    private record NeighborPreview(UniversalGeometry.Spec spec,java.util.List<UniversalGeometry.Neighbor> links,VoxelShape shape){}
    private static final java.util.Map<BlockPos,NeighborPreview> neighborCache=new java.util.HashMap<>();
    private static void renderTablet(WorldRenderContext context,MinecraftClient client,BlockHitResult hit){
        var pos=hit.getBlockPos().offset(hit.getSide());var design=TabletDesign.read(client.player.getMainHandStack());
        var neighbors=UniversalLinks.neighbors(client.world,pos);
        var key=new PreviewKey(client.world,pos,design,neighbors);
        if(!key.equals(lastKey)){
            lastKey=key;cachedMesh=UniversalGeometry.build(design.spec(),neighbors);cachedShape=ConstructorEntity.collision(cachedMesh.all());
            cachedSolidFaces=dev.architectura.GridGeometry.faces(cachedMesh.solid());cachedGlassFaces=dev.architectura.GridGeometry.faces(cachedMesh.glass());neighborCache.clear();
        }
        boolean allowed=client.player.isCreative()&&client.world.isChunkLoaded(pos)&&!client.world.isOutOfHeightLimit(pos)
            &&client.world.getWorldBorder().contains(pos)&&client.player.canModifyAt(client.world,pos)&&client.world.getBlockState(pos).isAir()
            &&client.world.doesNotIntersectEntities(null,cachedShape.offset(pos.getX(),pos.getY(),pos.getZ()));
        var cam=context.camera().getPos();var m=context.matrixStack();var consumers=context.consumers();
        double x=pos.getX()-cam.x,y=pos.getY()-cam.y,z=pos.getZ()-cam.z;
        if(mode==2&&allowed){m.push();m.translate(x,y,z);
            ConstructorRenderer.renderMesh(cachedSolidFaces,cachedGlassFaces,net.minecraft.registry.Registries.BLOCK.get(design.material()),design.glass(),m,consumers,WorldRenderer.getLightmapCoordinates(client.world,pos),OverlayTexture.DEFAULT_UV);
            m.pop();}
        var lines=consumers.getBuffer(RenderLayer.getLines());
        WorldRenderer.drawShapeOutline(m,lines,cachedShape,x,y,z,allowed?.25f:1f,allowed?1f:.22f,allowed?.65f:.15f,.85f,false);
        if(allowed)for(var n:neighbors){
            if(!UniversalGeometry.connects(design.spec(),n.spec(),n.dx(),n.dy(),n.dz()))continue;
            var q=pos.add(n.dx(),n.dy(),n.dz());
            var links=new java.util.ArrayList<>(UniversalLinks.neighbors(client.world,q));
            links.add(new UniversalGeometry.Neighbor(-n.dx(),-n.dy(),-n.dz(),design.spec()));
            var cached=neighborCache.get(q);
            if(cached==null||!cached.spec().equals(n.spec())||!cached.links().equals(links)){
                var next=UniversalGeometry.build(n.spec(),links);
                cached=new NeighborPreview(n.spec(),java.util.List.copyOf(links),ConstructorEntity.collision(next.all()));neighborCache.put(q,cached);
            }
            WorldRenderer.drawShapeOutline(m,lines,cached.shape(),q.getX()-cam.x,q.getY()-cam.y,q.getZ()-cam.z,.25f,.75f,1f,.55f,false);
        }
    }
}
