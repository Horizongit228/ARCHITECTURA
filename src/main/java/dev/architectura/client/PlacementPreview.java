package dev.architectura.client;
import dev.architectura.Architectura;
import dev.architectura.ArchitecturalBlock;
import dev.architectura.ConstructorEntity;
import dev.architectura.PrecisionChisel;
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
        var toggle=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.preview",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_G,"category.architectura"));
        var editor=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.architectura.constructor",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_K,"category.architectura"));
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(toggle.wasPressed()){
                mode=(mode+1)%3;if(client.player!=null)client.player.sendMessage(Text.translatable("message.architectura.preview_"+mode),true);
            }
            while(editor.wasPressed()){
                if(client.player!=null&&client.player.isCreative()&&client.world!=null&&client.currentScreen==null
                    &&client.crosshairTarget instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
                    &&client.world.getBlockEntity(hit.getBlockPos()) instanceof ConstructorEntity cell)
                    client.setScreen(new ConstructorScreen(cell));
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(PlacementPreview::render);
    }
    private static void render(WorldRenderContext context){
        var client=MinecraftClient.getInstance();
        if(mode==0||client.player==null||client.world==null||client.currentScreen!=null
            ||context.matrixStack()==null||context.consumers()==null
            ||!(client.crosshairTarget instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var stack=client.player.getMainHandStack();
        BlockPos pos;BlockState state;VoxelShape shape;boolean allowed;
        double px=0,py=0,pz=0;float scale=1;
        if(stack.getItem() instanceof PrecisionChisel chisel){
            var plan=chisel.plan(new ItemUsageContext(client.player,Hand.MAIN_HAND,hit));
            if(plan==null)return;
            var part=plan.part();pos=plan.pos();state=part.state();shape=part.shape();allowed=plan.allowed();
            px=part.x()/16.0;py=part.y()/16.0;pz=part.z()/16.0;scale=part.size()/16f;
        }else if(stack.getItem() instanceof BlockItem item&&item.getBlock() instanceof ArchitecturalBlock block){
            var placement=new ItemPlacementContext(client.player,Hand.MAIN_HAND,stack,hit);
            pos=placement.getBlockPos();state=block.getPlacementState(placement);if(state==null)return;
            shape=state.getOutlineShape(client.world,pos,ShapeContext.of(client.player));
            allowed=placement.canPlace()&&state.canPlaceAt(client.world,pos)&&client.world.canPlace(state,pos,ShapeContext.of(client.player));
        }else return;
        var cam=context.camera().getPos();var matrices=context.matrixStack();var consumers=context.consumers();
        double x=pos.getX()-cam.x,y=pos.getY()-cam.y,z=pos.getZ()-cam.z;
        if(mode==2&&allowed){
            matrices.push();matrices.translate(x+px,y+py,z+pz);matrices.scale(scale,scale,scale);
            client.getBlockRenderManager().renderBlockAsEntity(state,matrices,consumers,WorldRenderer.getLightmapCoordinates(client.world,pos),OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
        WorldRenderer.drawShapeOutline(matrices,consumers.getBuffer(RenderLayer.getLines()),shape,x,y,z,allowed?.25f:1f,allowed?1f:.22f,allowed?.65f:.15f,.85f,false);
    }
}
