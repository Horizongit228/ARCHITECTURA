package dev.architectura.client;
import dev.architectura.ConstructorEntity;
import dev.architectura.ConstructorNetworking;
import dev.architectura.GridGeometry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayDeque;

final class ConstructorScreen extends Screen{
    private static long[] clipboard;
    private final BlockPos pos;
    private final ConstructorEntity original;
    private long[] grid;
    private final ArrayDeque<long[]> undo=new ArrayDeque<>();
    private int layer=0,gx,gy,step,right;
    private boolean paint=true;
    private ButtonWidget apply,texture;
    ConstructorScreen(ConstructorEntity e){super(Text.translatable("screen.architectura.constructor"));original=e;pos=e.getPos();grid=e.grid();}
    private Text t(String key){return Text.translatable("screen.architectura."+key);}
    private void checkpoint(){if(undo.size()==32)undo.removeFirst();undo.addLast(grid.clone());}
    private ButtonWidget button(String key,int x,int y,int w,Runnable action){
        return addDrawableChild(ButtonWidget.builder(t(key),b->action.run()).dimensions(x,y,w,18).build());
    }
    @Override protected void init(){
        step=Math.max(4,Math.min(9,Math.min((height-74)/16,(width-156)/16)));
        int total=16*step+140;gx=Math.max(4,(width-total)/2);gy=29;right=gx+16*step+8;
        button("lower",gx,gy+16*step+4,42,()->layer=Math.max(0,layer-1));
        button("higher",gx+46,gy+16*step+4,42,()->layer=Math.min(15,layer+1));
        button("fill",right,gy,64,()->fill(true));
        button("clear",right+66,gy,64,()->fill(false));
        button("copy_below",right,gy+20,130,()->{if(layer>0){checkpoint();for(int z=0;z<16;z++)for(int x=0;x<16;x++)GridGeometry.set(grid,x,layer,z,GridGeometry.get(grid,x,layer-1,z));}});
        button("rotate",right,gy+40,64,()->{checkpoint();grid=GridGeometry.rotate(grid);});
        button("mirror",right+66,gy+40,64,()->{checkpoint();grid=GridGeometry.mirror(grid);});
        button("copy",right,gy+60,64,()->clipboard=grid.clone());
        button("paste",right+66,gy+60,64,()->{if(clipboard!=null){checkpoint();grid=clipboard.clone();}});
        button("undo",right,gy+80,130,()->{if(!undo.isEmpty())grid=undo.removeLast();});
        texture=button("texture_on",right,gy+100,130,()->{paint=!paint;texture.setMessage(t(paint?"texture_on":"texture_off"));});
        texture.setMessage(t(paint?"texture_on":"texture_off"));
        apply=button("apply",right,height-23,130,()->{
            if(GridGeometry.valid(grid)&&ClientPlayNetworking.canSend(ConstructorNetworking.Edit.ID)){
                ClientPlayNetworking.send(new ConstructorNetworking.Edit(pos,grid.clone(),paint));close();
            }
        });
    }
    private void fill(boolean value){checkpoint();for(int z=0;z<16;z++)for(int x=0;x<16;x++)GridGeometry.set(grid,x,layer,z,value);}
    private boolean edit(double mx,double my,int button){
        if(button!=0&&button!=1)return false;
        int x=(int)Math.floor((mx-gx)/step),z=(int)Math.floor((my-gy)/step);
        if(x<0||x>=16||z<0||z>=16)return false;
        GridGeometry.set(grid,x,layer,z,button==0);return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(x>=gx&&x<gx+step*16&&y>=gy&&y<gy+step*16&&(button==0||button==1)){checkpoint();return edit(x,y,button);}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        return edit(x,y,button)||super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void renderBackground(DrawContext c,int mouseX,int mouseY,float delta){}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        c.fill(0,0,width,height,0xee151b23);
        c.drawCenteredTextWithShadow(textRenderer,title,width/2,8,0xffe6c898);
        c.drawTextWithShadow(textRenderer,Text.translatable("screen.architectura.layer",layer+1,GridGeometry.count(grid)),gx,19,0xffe2e8ef);
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int color=GridGeometry.get(grid,x,layer,z)?0xffc6ae82:layer>0&&GridGeometry.get(grid,x,layer-1,z)?0xff54626e:0xff27323e;
            int a=gx+x*step,b=gy+z*step;c.fill(a,b,a+step-1,b+step-1,color);
        }
        int py=gy+122;
        if(py+35<height-23){
            for(int y=0;y<16;y++)for(int x=0;x<16;x++){
                boolean front=false,side=false;
                for(int z=0;z<16;z++){front|=GridGeometry.get(grid,x,y,z);side|=GridGeometry.get(grid,z,y,x);}
                c.fill(right+x*2,py+(15-y)*2,right+x*2+2,py+(16-y)*2,front?0xffc6ae82:0xff28313b);
                c.fill(right+40+x*2,py+(15-y)*2,right+42+x*2,py+(16-y)*2,side?0xffc6ae82:0xff28313b);
            }
            var material=original.materialBlock();
            if(paint&&client!=null&&client.player!=null&&client.player.getOffHandStack().getItem() instanceof BlockItem bi)material=bi.getBlock();
            c.drawItem(new ItemStack(material),right+92,py+7);
        }
        if(gy+step*16+25<height-9)c.drawTextWithShadow(textRenderer,t("hint"),gx,gy+step*16+24,0xffaebac7);
        apply.active=GridGeometry.valid(grid)&&ClientPlayNetworking.canSend(ConstructorNetworking.Edit.ID);
        super.render(c,mx,my,delta);
    }
}
