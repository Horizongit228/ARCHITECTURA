package dev.architectura.client;
import dev.architectura.ConstructorEntity;
import dev.architectura.ConstructorNetworking;
import dev.architectura.UniversalGeometry;
import dev.architectura.UniversalLinks;
import dev.architectura.GridGeometry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItem;
import java.util.List;

final class UniversalScreen extends Screen{
    private final ConstructorEntity original;
    private UniversalGeometry.Spec spec;
    private UniversalGeometry.Mesh mesh;
    private boolean paint=true;
    private int color;
    private int left,top,panel;
    private ButtonWidget kind,angle,align,style,auto,glass,texture,apply;
    private SliderWidget w,h,d;
    UniversalScreen(ConstructorEntity cell){
        super(Text.translatable("screen.architectura.universal"));
        original=cell;spec=cell.spec()==null?UniversalGeometry.Spec.preset(0):cell.spec();color=cell.glassColor();
    }
    private Text t(String k){return Text.translatable("screen.architectura."+k);}
    private ButtonWidget button(Text label,int x,int y,int width,Runnable action){
        return addDrawableChild(ButtonWidget.builder(label,b->action.run()).dimensions(x,y,width,18).build());
    }
    private void rebuild(){
        mesh=UniversalGeometry.build(spec,UniversalLinks.neighbors(original.getWorld(),original.getPos()));
        if(kind!=null){
            kind.setMessage(t("form_"+UniversalGeometry.KINDS[spec.kind()]));
            angle.setMessage(Text.literal((spec.angle()*45)+"°"));
            align.setMessage(t("studio_align_"+spec.align()));
            style.setMessage(Text.translatable("screen.architectura.studio_style",spec.style()+1));
            auto.setMessage(t(spec.auto()?"studio_join_on":"studio_join_off"));
            glass.setMessage(t("studio_glass_"+color));
            texture.setMessage(t(paint?"texture_on":"texture_off"));
        }
    }
    private void replace(int width,int height,int depth,int a,int l,int s,boolean join){
        spec=new UniversalGeometry.Spec(spec.kind(),width,height,depth,a,l,s,join);rebuild();
    }
    private SliderWidget slider(String key,int v,int x,int y,java.util.function.IntConsumer update){
        return addDrawableChild(new SliderWidget(x,y,panel,18,Text.empty(),(v-1)/15.0){
            @Override protected void updateMessage(){setMessage(Text.translatable("screen.architectura."+key,1+(int)Math.round(value*15)));}
            @Override protected void applyValue(){update.accept(1+(int)Math.round(value*15));updateMessage();}
        });
    }
    private void copy(){
        StringBuilder s=new StringBuilder("ARCH6:");
        for(int n:spec.data())s.append(n).append(',');
        s.append(color);
        if(client!=null)client.keyboard.setClipboard(s.toString());
    }
    private void paste(){
        if(client==null)return;
        String s=client.keyboard.getClipboard();
        if(!s.startsWith("ARCH6:")||s.length()>100)return;
        try{
            String[] parts=s.substring(6).split(",");if(parts.length!=9)return;
            int[] a=new int[8];for(int i=0;i<8;i++)a[i]=Integer.parseInt(parts[i]);
            var p=UniversalGeometry.Spec.read(a);int c=Integer.parseInt(parts[8]);
            if(p!=null&&c>=0&&c<=4){spec=p;color=c;clearChildren();init();}
        }catch(NumberFormatException ignored){}
    }
    @Override protected void init(){
        panel=Math.min(158,Math.max(106,width/2-12));left=Math.max(4,(width-panel*2-12)/2);top=23;
        kind=button(t("form_"+UniversalGeometry.KINDS[spec.kind()]),left,top,panel,()->{
            int next=Math.floorMod(spec.kind()+(Screen.hasShiftDown()?-1:1),UniversalGeometry.KINDS.length);
            spec=UniversalGeometry.Spec.preset(next);clearChildren();init();
        });
        w=slider("studio_width",spec.width(),left,top+20,v->replace(v,spec.height(),spec.depth(),spec.angle(),spec.align(),spec.style(),spec.auto()));
        h=slider("studio_height",spec.height(),left,top+40,v->replace(spec.width(),v,spec.depth(),spec.angle(),spec.align(),spec.style(),spec.auto()));
        d=slider("studio_depth",spec.depth(),left,top+60,v->replace(spec.width(),spec.height(),v,spec.angle(),spec.align(),spec.style(),spec.auto()));
        int half=(panel-2)/2;
        angle=button(Text.empty(),left,top+80,half,()->replace(spec.width(),spec.height(),spec.depth(),Math.floorMod(spec.angle()+(Screen.hasShiftDown()?-1:1),8),spec.align(),spec.style(),spec.auto()));
        style=button(Text.empty(),left+half+2,top+80,panel-half-2,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),spec.align(),(spec.style()+1)%5,spec.auto()));
        align=button(Text.empty(),left,top+100,panel,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),(spec.align()+1)%7,spec.style(),spec.auto()));
        auto=button(Text.empty(),left,top+120,panel,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),spec.align(),spec.style(),!spec.auto()));
        int r=left+panel+12;
        texture=button(Text.empty(),r,top+80,panel,()->{paint=!paint;rebuild();});
        glass=button(Text.empty(),r,top+100,panel,()->{color=(color+1)%5;rebuild();});
        button(t("studio_export"),r,top+120,half,this::copy);
        button(t("studio_import"),r+half+2,top+120,panel-half-2,this::paste);
        button(t("studio_voxels"),left,height-22,panel,()->{if(client!=null)client.setScreen(new ConstructorScreen(original));});
        apply=button(t("apply"),r,height-22,panel,()->{
            if(ClientPlayNetworking.canSend(ConstructorNetworking.Preset.ID)){
                ClientPlayNetworking.send(new ConstructorNetworking.Preset(original.getPos(),spec.data(),paint,color));close();
            }
        });
        rebuild();
        w.setMessage(Text.translatable("screen.architectura.studio_width",spec.width()));
        h.setMessage(Text.translatable("screen.architectura.studio_height",spec.height()));
        d.setMessage(Text.translatable("screen.architectura.studio_depth",spec.depth()));
    }
    private void projection(DrawContext c,int left,int top,int step,int view){
        long[] solid=mesh.solid(),glass=mesh.glass();
        for(int a=0;a<16;a++)for(int b=0;b<16;b++){
            boolean s=false,g=false;
            for(int n=0;n<16;n++){
                int x=view==2?n:a,y=view==0?n:15-b,z=view==0?b:view==1?n:a;
                s|=GridGeometry.get(solid,x,y,z);g|=GridGeometry.get(glass,x,y,z);
            }
            int shade=s?0xffd0b184:g?0xff70bdd4:0xff2b3642;
            c.fill(left+a*step,top+b*step,left+(a+1)*step-1,top+(b+1)*step-1,shade);
        }
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        c.fill(0,0,width,height,0xee151b23);c.drawCenteredTextWithShadow(textRenderer,title,width/2,7,0xffe6c898);
        int r=left+panel+12,step=Math.max(2,Math.min(3,(panel-8)/48));
        for(int view=0;view<3;view++)projection(c,r+view*(16*step+3),top+10,step,view);
        var block=original.materialBlock();
        if(paint&&client!=null&&client.player!=null&&client.player.getOffHandStack().getItem() instanceof BlockItem i)block=i.getBlock();
        c.drawItem(new ItemStack(block),r,top+63);
        c.drawTextWithShadow(textRenderer,Text.literal(GridGeometry.count(mesh.all())+" / 4096"),r+20,top+65,0xffd9c5a5);
        apply.active=ClientPlayNetworking.canSend(ConstructorNetworking.Preset.ID);
        super.render(c,mx,my,delta);
    }
}
