package dev.architectura.client;
import dev.architectura.ConstructorEntity;
import dev.architectura.ConstructorNetworking;
import dev.architectura.UniversalGeometry;
import dev.architectura.UniversalLinks;
import dev.architectura.GridGeometry;
import dev.architectura.TabletDesign;
import dev.architectura.TabletNetworking;
import dev.architectura.TabletItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.widget.TextFieldWidget;
import java.util.ArrayList;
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
    private final ItemStack tablet;
    private Identifier material;
    private int project;
    private final List<Identifier> materials=new ArrayList<>();
    private String filter="";
    private TextFieldWidget search;
    private ButtonWidget materialButton,projectButton;
    private final TabletDesign.Design[] projects=new TabletDesign.Design[TabletDesign.SLOTS];
    private UniversalGeometry.Spec spec;
    private UniversalGeometry.Mesh mesh;
    private boolean paint=true;
    private int color;
    private int left,top,panel,rowHeight=20,footer,view=1;
    private ButtonWidget viewButton;
    private ButtonWidget kind,angle,align,style,auto,glass,texture,apply;
    private SliderWidget w,h,d;
    UniversalScreen(ConstructorEntity cell){
        super(Text.translatable("screen.architectura.universal"));
        original=cell;tablet=null;spec=cell.spec()==null?UniversalGeometry.Spec.preset(0):cell.spec();color=cell.glassColor();material=cell.material();
    }
    UniversalScreen(ItemStack stack){
        super(Text.translatable("screen.architectura.tablet_title"));
        original=null;tablet=stack.copy();project=TabletDesign.active(stack);
        for(int i=0;i<projects.length;i++)projects[i]=TabletDesign.read(stack,i);
        var design=projects[project];spec=design.spec();material=design.material();color=design.glass();
        for(Identifier id:Registries.BLOCK.getIds())if(TabletDesign.allowedMaterial(id))materials.add(id);
        materials.sort(java.util.Comparator.comparing(Identifier::toString));
    }
    private void saveDraft(){if(tablet!=null)projects[project]=new TabletDesign.Design(spec,material,color);}
    private void nextMaterial(int direction){
        var matches=materials.stream().filter(id->id.toString().contains(filter.toLowerCase(java.util.Locale.ROOT))||
            Registries.BLOCK.get(id).getName().getString().toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT))).toList();
        if(matches.isEmpty())return;
        int i=matches.indexOf(material);
        material=matches.get(i<0?0:Math.floorMod(i+direction,matches.size()));rebuild();
    }
    private Text t(String k){return Text.translatable("screen.architectura."+k);}
    private ButtonWidget button(Text label,int x,int y,int width,Runnable action){
        return addDrawableChild(new ButtonWidget(x,y,width,rowHeight-2,label,b->action.run(),supplier->supplier.get()){
            @Override public void renderWidget(DrawContext c,int mx,int my,float delta){
                boolean highlighted=isHovered()||isFocused();
                boolean primary=this==apply;
                int x=getX(),y=getY(),w=getWidth(),h=getHeight();
                c.fill(x,y,x+w,y+h,active?(highlighted?0xff77c9bb:primary?0xff559e92:0xff405766):0xff283642);
                c.fill(x+1,y+1,x+w-1,y+h-1,active?(highlighted?0xff294e53:primary?0xff234e48:0xff20313f):0xff19232d);
                String label=textRenderer.trimToWidth(getMessage().getString(),w-8);
                c.drawCenteredTextWithShadow(textRenderer,label,x+w/2,y+(h-8)/2,active?0xffe6f4f3:0xff8d9ca5);
            }
        });
    }
    private void rebuild(){
        mesh=original==null?UniversalGeometry.base(spec):UniversalGeometry.build(spec,UniversalLinks.neighbors(original.getWorld(),original.getPos()));
        if(kind!=null){
            // Irrelevant parameters must not appear to change an unchanged shape.
            if(d!=null)d.active=switch(spec.kind()){case UniversalGeometry.WALL,UniversalGeometry.BORDER,UniversalGeometry.BEAM,UniversalGeometry.COLUMN,UniversalGeometry.RAIL,UniversalGeometry.CORNICE,UniversalGeometry.GUTTER->false;default->true;};
            if(glass!=null)glass.active=spec.kind()==UniversalGeometry.WINDOW;
            if(style!=null)style.active=switch(spec.kind()){case UniversalGeometry.WALL,UniversalGeometry.BORDER,UniversalGeometry.BEAM,UniversalGeometry.SLAB,UniversalGeometry.CURVE,UniversalGeometry.VAULT,UniversalGeometry.GUTTER,UniversalGeometry.BUTTRESS,UniversalGeometry.ARCH_RING,UniversalGeometry.ARCH->false;default->true;};
            kind.setMessage(t("form_"+UniversalGeometry.KINDS[spec.kind()]));
            angle.setMessage(Text.literal((spec.angle()*45)+"°"));
            align.setMessage(t("studio_align_"+spec.align()));
            style.setMessage(Text.translatable("screen.architectura.studio_style",spec.style()+1));
            auto.setMessage(t(spec.auto()?"studio_join_on":"studio_join_off"));
            glass.setMessage(t("studio_glass_"+color));
            if(texture!=null)texture.setMessage(t(paint?"texture_on":"texture_off"));
            if(materialButton!=null)materialButton.setMessage(Registries.BLOCK.get(material).getName());
            if(projectButton!=null)projectButton.setMessage(Text.translatable("screen.architectura.tablet_project",project+1));
        }
    }
    private void replace(int width,int height,int depth,int a,int l,int s,boolean join){
        spec=new UniversalGeometry.Spec(spec.kind(),width,height,depth,a,l,s,join);rebuild();
    }
    private SliderWidget slider(String key,int v,int x,int y,java.util.function.IntConsumer update){
        return addDrawableChild(new SliderWidget(x,y,panel,rowHeight-2,Text.empty(),(v-1)/15.0){
            @Override protected void updateMessage(){setMessage(Text.translatable("screen.architectura."+key,1+(int)Math.round(value*15)));}
            @Override protected void applyValue(){update.accept(1+(int)Math.round(value*15));updateMessage();}
            @Override public void renderWidget(DrawContext c,int mx,int my,float delta){
                int x=getX(),y=getY(),w=getWidth(),h=getHeight();
                c.fill(x,y,x+w,y+h,active?0xff405766:0xff293844);
                c.fill(x+1,y+1,x+w-1,y+h-1,0xff172732);
                int fill=(int)Math.round((w-4)*value);
                c.fill(x+2,y+2,x+2+fill,y+h-2,active?0xff28554f:0xff22303b);
                int knob=x+2+(int)Math.round((w-8)*value);
                c.fill(knob,y+2,knob+4,y+h-2,active?0xff73cbb9:0xff516471);
                c.drawCenteredTextWithShadow(textRenderer,getMessage(),x+w/2,y+(h-8)/2,0xfff0f7f6);
            }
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
        panel=Math.min(208,Math.max(88,(width-28)/2));left=(width-panel*2-12)/2;top=29;rowHeight=Math.max(12,Math.min(24,(height-top-30)/9));footer=top+9*rowHeight+3;
        kind=button(t("form_"+UniversalGeometry.KINDS[spec.kind()]),left,top,panel,()->{
            int next=Math.floorMod(spec.kind()+(Screen.hasShiftDown()?-1:1),UniversalGeometry.KINDS.length);
            spec=UniversalGeometry.Spec.preset(next);clearChildren();init();
        });
        w=slider("studio_width",spec.width(),left,top+1*rowHeight,v->replace(v,spec.height(),spec.depth(),spec.angle(),spec.align(),spec.style(),spec.auto()));
        h=slider("studio_height",spec.height(),left,top+2*rowHeight,v->replace(spec.width(),v,spec.depth(),spec.angle(),spec.align(),spec.style(),spec.auto()));
        d=slider("studio_depth",spec.depth(),left,top+3*rowHeight,v->replace(spec.width(),spec.height(),v,spec.angle(),spec.align(),spec.style(),spec.auto()));
        int half=(panel-2)/2;
        angle=button(Text.empty(),left,top+4*rowHeight,half,()->replace(spec.width(),spec.height(),spec.depth(),Math.floorMod(spec.angle()+(Screen.hasShiftDown()?-1:1),8),spec.align(),spec.style(),spec.auto()));
        style=button(Text.empty(),left+half+2,top+4*rowHeight,panel-half-2,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),spec.align(),(spec.style()+1)%5,spec.auto()));
        align=button(Text.empty(),left,top+5*rowHeight,panel,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),(spec.align()+1)%7,spec.style(),spec.auto()));
        auto=button(Text.empty(),left,top+6*rowHeight,panel,()->replace(spec.width(),spec.height(),spec.depth(),spec.angle(),spec.align(),spec.style(),!spec.auto()));
        int r=left+panel+12;
        viewButton=button(t("tablet_view_"+view),r,top,panel,()->{view=(view+1)%3;viewButton.setMessage(t("tablet_view_"+view));});
        if(tablet==null)texture=button(Text.empty(),r,top+6*rowHeight,panel,()->{paint=!paint;rebuild();});
        else{
            search=addDrawableChild(new TextFieldWidget(textRenderer,r,top+5*rowHeight,panel,rowHeight-2,t("tablet_search")));
            search.setMaxLength(80);search.setText(filter);search.setSuggestion(filter.isEmpty()?t("tablet_search").getString():null);search.setChangedListener(v->{filter=v;search.setSuggestion(v.isEmpty()?t("tablet_search").getString():null);});
            materialButton=button(Text.empty(),r,top+6*rowHeight,panel,()->nextMaterial(Screen.hasShiftDown()?-1:1));
        }
        glass=button(Text.empty(),r,top+7*rowHeight,panel,()->{color=(color+1)%5;rebuild();});
        button(t("studio_export"),r,top+8*rowHeight,half,this::copy);
        button(t("studio_import"),r+half+2,top+8*rowHeight,panel-half-2,this::paste);
        if(tablet==null)button(t("studio_voxels"),left,footer,panel,()->{if(client!=null)client.setScreen(new ConstructorScreen(original));});
        else projectButton=button(Text.empty(),left,footer,panel,()->{
            saveDraft();if(ClientPlayNetworking.canSend(TabletNetworking.Save.ID))ClientPlayNetworking.send(new TabletNetworking.Save(project,spec.data(),material,color));project=Math.floorMod(project+(Screen.hasShiftDown()?-1:1),TabletDesign.SLOTS);var d=projects[project];spec=d.spec();material=d.material();color=d.glass();clearChildren();init();
        });
        apply=button(t(tablet==null?"apply":"tablet_save"),r,footer,panel,()->{
            if(tablet!=null){
                if(client!=null&&client.player!=null&&client.player.getMainHandStack().getItem() instanceof TabletItem&&ClientPlayNetworking.canSend(TabletNetworking.Save.ID)){
                    saveDraft();ClientPlayNetworking.send(new TabletNetworking.Save(project,spec.data(),material,color));close();
                }
            }else if(ClientPlayNetworking.canSend(ConstructorNetworking.Preset.ID)){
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
            int shade=s?0xffd0b184:g?0xff70bdd4:0xff243746;
            int gap=step>=4?1:0;
            c.fill(left+a*step,top+b*step,left+(a+1)*step-gap,top+(b+1)*step-gap,shade);
        }
    }
    @Override public boolean shouldPause(){return false;}
    // Screen.render invokes renderBackground before the drawable widgets.
    // Our custom surface is already painted: a second blur would affect it.
    @Override public void renderBackground(DrawContext c,int mouseX,int mouseY,float delta){}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int right=left+panel+12,end=right+panel;
        c.fill(0,0,width,height,0xff0b1118);
        c.fill(left-6,5,end+6,footer+rowHeight+5,0xff405766);
        c.fill(left-5,6,end+5,footer+rowHeight+4,0xff121e29);
        c.fill(left-3,8,end+3,24,0xff203747);
        c.drawCenteredTextWithShadow(textRenderer,title,width/2,12,0xff8ce6d8);
        c.fill(left,top+7*rowHeight,left+panel,top+9*rowHeight-2,0xff192a36);
        c.drawTextWithShadow(textRenderer,t("tablet_summary"),left+5,top+7*rowHeight+3,0xff83cbbf);
        c.drawTextWithShadow(textRenderer,Text.literal(GridGeometry.count(mesh.all())+" / 4096"),left+5,top+8*rowHeight+2,0xffe5eee9);
        int py=top+rowHeight,ph=4*rowHeight-2;
        c.fill(right,py,end,py+ph,0xff192a36);
        int step=Math.max(1,Math.min((panel-8)/16,(ph-4)/16));
        projection(c,right+(panel-16*step)/2,py+(ph-16*step)/2,step,view);
        var block=tablet==null?original.materialBlock():Registries.BLOCK.get(material);
        if(tablet==null&&paint&&client!=null&&client.player!=null&&client.player.getOffHandStack().getItem() instanceof BlockItem i)block=i.getBlock();
        if(panel>=115&&ph>=20)c.drawItem(new ItemStack(block),end-20,py+3);
        if(tablet!=null&&search!=null){
            // Search does not silently select a different texture while typing.
            // Clicking the material button selects the first/next matching item.
            materialButton.active=materials.stream().anyMatch(id->id.toString().contains(filter.toLowerCase(java.util.Locale.ROOT))||
                Registries.BLOCK.get(id).getName().getString().toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT)));
        }
        apply.active=tablet==null?ClientPlayNetworking.canSend(ConstructorNetworking.Preset.ID):ClientPlayNetworking.canSend(TabletNetworking.Save.ID);
        super.render(c,mx,my,delta);
    }
}
