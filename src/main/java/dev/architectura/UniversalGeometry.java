package dev.architectura;

import java.util.ArrayList;
import java.util.List;

/** Pure, deterministic parametric grid geometry. Parameters and texture are independent. */
public final class UniversalGeometry {
    public static final String[] KINDS={"wall","slab","beam","column","border","window","rail","roof","arch","cornice","curve","dome","vault","stair","gutter","buttress","lattice","arch_ring"};
    public static final int WALL=0,SLAB=1,BEAM=2,COLUMN=3,BORDER=4,WINDOW=5,RAIL=6,ROOF=7,ARCH=8,CORNICE=9,CURVE=10,DOME=11,VAULT=12,STAIR=13,GUTTER=14,BUTTRESS=15,LATTICE=16,ARCH_RING=17;
    private UniversalGeometry(){}
    public record Spec(int kind,int width,int height,int depth,int angle,int align,int style,boolean auto) {
        public boolean valid(){return kind>=0&&kind<KINDS.length&&width>=1&&width<=16&&height>=1&&height<=16&&depth>=1&&depth<=16&&angle>=0&&angle<8&&align>=0&&align<7&&style>=0&&style<5;}
        public int[] data(){return new int[]{kind,width,height,depth,angle,align,style,auto?1:0};}
        public static Spec read(int[] a){
            if(a==null||a.length!=8||a[7]<0||a[7]>1)return null;
            var s=new Spec(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7]==1);return s.valid()?s:null;
        }
        public Spec rotate(int steps){return new Spec(kind,width,height,depth,Math.floorMod(angle+steps,8),align,style,auto);}
        public static Spec preset(int kind){
            int w=switch(kind){case COLUMN->10;case BORDER,GUTTER->6;case LATTICE->2;case WINDOW->2;case SLAB->16;default->4;};
            int h=switch(kind){case BEAM,BORDER,SLAB,GUTTER->4;case CORNICE->5;default->16;};
            return new Spec(kind,w,h,kind==WINDOW?4:kind==ARCH?8:16,0,0,0,true);
        }
    }
    public record Mesh(long[] solid,long[] glass){
        public long[] all(){long[] a=solid.clone();for(int i=0;i<a.length;i++)a[i]|=glass[i];return a;}
    }
    public record Neighbor(int dx,int dy,int dz,Spec spec){}
    private record Offset(int x,int y,int z){}
    private static double sq(double x){return x*x;}
    private static boolean between(double a,double b,double v){return v>=a-1e-8&&v<b-1e-8;}
    private static boolean centered(double v,double half){return between(-half,half,v);}
    private static boolean raw(Spec s,double x,double y,double z,boolean glass){
        double rad=s.angle*Math.PI/4, c=Math.cos(rad),sn=Math.sin(rad);
        double u=(x-8)*c+(z-8)*sn,v=-(x-8)*sn+(z-8)*c;
        double w=s.width/2.0,h=s.height,d=s.depth/2.0;
        if(glass&&s.kind!=WINDOW)return false;
        return switch(s.kind){
            case WALL,BORDER->!glass&&centered(v,w)&&y<h;
            case SLAB->!glass&&y<h&&centered(u,w)&&centered(v,d);
            case BEAM->!glass&&centered(v,w)&&centered(y-8,h/2);
            case COLUMN->!glass&&y<h&&(s.style==0?sq(u)+sq(v)<=sq(w):s.style==1?centered(u,w)&&centered(v,w):Math.abs(u)+Math.abs(v)<w*1.35);
            case WINDOW->{
                double rim=Math.min(6,s.width),dep=Math.max(2,Math.min(12,s.depth))/2.0;
                boolean aperture=Math.abs(u)<8&&y<h;
                boolean frame=aperture&&(Math.abs(u)>=8-rim||y<rim||y>=h-rim||
                    (s.style==1&&Math.abs(u)<rim/2)||(s.style==2&&(Math.abs(u)<rim/2||Math.abs(y-h/2)<rim/2)));
                yield glass?aperture&&!frame&&Math.abs(v)<1:frame&&Math.abs(v)<dep;
            }
            case RAIL->!glass&&centered(v,w)&&(between(Math.max(0,h-2),h,y)||
                (s.style>0&&between(h*.35,h*.35+2,y))||
                (Math.abs(u-(u<0?-5:5))<1.25&&y<h&&Math.abs(v)<Math.min(1.5,w)));
            case ROOF->!glass&&centered(u,d)&&y<h&&y<=h*(s.style%2==0?(v+8)/16:(8-v)/16)
                &&(s.style<2||y>=h*(s.style%2==0?(v+8)/16:(8-v)/16)-s.width);
            case ARCH->{
                double r=Math.max(2,Math.min(8,h/2)), q=y-(h-r);
                boolean opening=Math.abs(u)<r-Math.min(s.width,r-1)&&(q<=0||sq(u)+sq(q)<sq(r-Math.min(s.width,r-1)));
                yield !glass&&Math.abs(v)<d&&Math.abs(u)<=r&&y<h&&(q<=0||sq(u)+sq(q)<=sq(r))&&!opening;
            }
            case CORNICE->!glass&&y<h&&Math.abs(v)<Math.min(8,w+(s.style%2==0?y:h-y)*.4);
            case CURVE->!glass&&y<h&&u>=0&&v>=0&&Math.abs(Math.sqrt(sq(u)+sq(v))-(Math.max(1,d-w/2)))<Math.max(.7,w/2);
            case DOME->{
                double distance=sq(u/Math.max(1,w))+sq(v/Math.max(1,d))+sq(y/h);
                yield !glass&&distance<=1&&(s.style==0||distance>=Math.max(0,1-s.width/18.0));
            }
            case VAULT->{
                double r=Math.max(2,s.depth/2.0),q=y/h;
                double n=sq(v/r)+sq(q);
                yield !glass&&n<=1&&n>=Math.max(0,1-s.width/12.0);
            }
            case STAIR->!glass&&centered(u,d)&&y<Math.min(h,Math.ceil((v+8)/(16.0/(s.style+2)))*h/(s.style+2));
            case GUTTER->!glass&&centered(v,w)&&y<h&&(y<Math.min(2,h)||Math.abs(v)>=Math.max(0,w-1.5));
            case BUTTRESS->!glass&&centered(u,w)&&y<h&&v>=-d&&v<d*(1-y/h);
            case LATTICE->!glass&&y<h&&centered(v,d/4)&&(Math.abs(u)>=7||y<1||y>=h-1||Math.floorMod((int)Math.floor(u+8),(s.style+3))<Math.min(2,s.width)||Math.floorMod((int)y,s.style+3)<1);
            case ARCH_RING->!glass&&centered(v,d)&&y<h&&Math.abs(Math.sqrt(sq(u)+sq(y))-(Math.min(h,8)-s.width/2.0))<=s.width/2.0;
            default->false;
        };
    }
    private static Offset offset(Spec s,long[] all){
        int x=16,y=16,z=16,X=-1,Y=-1,Z=-1;
        for(var b:GridGeometry.boxes(all)){x=Math.min(x,b.x());y=Math.min(y,b.y());z=Math.min(z,b.z());X=Math.max(X,b.X());Y=Math.max(Y,b.Y());Z=Math.max(Z,b.Z());}
        if(X<0)return new Offset(0,0,0);
        int dx=0,dy=0,dz=0;
        switch(s.align){case 1->dz=-z;case 2->dx=16-X;case 3->dz=16-Z;case 4->dx=-x;case 5->dy=-y;case 6->dy=16-Y;}
        return new Offset(dx,dy,dz);
    }
    private static long[] shift(long[] a,Offset o){
        if(o.x==0&&o.y==0&&o.z==0)return a;
        long[] b=new long[64];for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)
            if(GridGeometry.get(a,x,y,z))GridGeometry.set(b,x+o.x,y+o.y,z+o.z,true);
        return b;
    }
    public static Mesh base(Spec s){
        long[] a=new long[64],b=new long[64];
        for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            boolean solid=raw(s,x+.5,y+.5,z+.5,false);
            if(solid)GridGeometry.set(a,x,y,z,true);
            else if(raw(s,x+.5,y+.5,z+.5,true))GridGeometry.set(b,x,y,z,true);
        }
        // Every allowed parameter combination must remain selectable.
        if(GridGeometry.count(a)+GridGeometry.count(b)==0)GridGeometry.set(a,7,0,7,true);
        Mesh m=new Mesh(a,b);Offset o=offset(s,m.all());return new Mesh(shift(a,o),shift(b,o));
    }
    private static int family(int k){return k==WALL||k==BORDER?1:k==BEAM?2:k==RAIL?3:k==WINDOW?4:0;}
    private static boolean axis(Spec s,int dx,int dz){
        return Math.abs(Math.cos(s.angle*Math.PI/4)*dz-Math.sin(s.angle*Math.PI/4)*dx)<1e-6;
    }
    public static boolean connects(Spec a,Spec b,int dx,int dy,int dz){
        if(!a.auto||!b.auto||family(a.kind)==0||family(a.kind)!=family(b.kind)||Math.abs(dx)>1||Math.abs(dy)>1||Math.abs(dz)>1||(dx==0&&dy==0&&dz==0))return false;
        if(a.kind==WINDOW){
            if(a.angle%4!=b.angle%4||a.angle%2!=0||a.align!=b.align||a.width!=b.width||a.depth!=b.depth||a.height!=b.height||a.style!=0||b.style!=0)return false;
            if(dy!=0)return dx==0&&dz==0&&a.height==16&&a.align<=4;
            return Math.abs(dx)+Math.abs(dz)==1&&axis(a,dx,dz);
        }
        if(dy!=0||a.align>=5||b.align>=5)return false;
        if(a.kind!=BEAM&&a.height!=b.height)return false;
        // A diagonal neighbor must actually point along the diagonal; do not
        // join unrelated parallel diagonal runs just because corners touch.
        if(dx!=0&&dz!=0)return a.align==0&&b.align==0&&(axis(a,dx,dz)&&axis(b,dx,dz));
        return true;
    }
    private static double[] center(Spec s){
        var m=base(s);var boxes=GridGeometry.boxes(m.all());int x=16,z=16,X=0,Z=0;
        for(var b:boxes){x=Math.min(x,b.x());z=Math.min(z,b.z());X=Math.max(X,b.X());Z=Math.max(Z,b.Z());}
        return new double[]{(x+X)/2.0,(z+Z)/2.0};
    }
    public static Mesh build(Spec s,List<Neighbor> neighbors){
        if(!s.valid())throw new IllegalArgumentException("Invalid preset");
        List<Neighbor> links=new ArrayList<>();for(var n:neighbors)if(connects(s,n.spec,n.dx,n.dy,n.dz))links.add(n);
        if(links.isEmpty())return base(s);
        if(s.kind==WINDOW)return window(s,links);
        // Preserve the exact profile along a homogeneous straight run,
        // instead of rasterizing a series of rounded endpoint arms.
        if(links.stream().allMatch(n->n.dy==0&&axis(s,n.dx,n.dz)&&n.spec.width==s.width&&n.spec.height==s.height&&n.spec.align==s.align&&n.spec.style==s.style&&axis(n.spec,n.dx,n.dz)))return base(s);
        double[] c=center(s);
        long[] out=new long[64];
        for(var n:links){
            double[] nc=center(n.spec);double ex,ez;
            // Each pair uses the same face coordinate even when both are
            // shifted or have different thicknesses.
            if(n.dx!=0&&n.dz!=0){ex=n.dx>0?16:0;ez=n.dz>0?16:0;}
            else if(n.dx!=0){ex=n.dx>0?16:0;ez=(c[1]+nc[1])/2;}
            else{ex=(c[0]+nc[0])/2;ez=n.dz>0?16:0;}
            arm(out,s,c[0],c[1],ex,ez,(s.width+n.spec.width)/2.0,(s.height+n.spec.height)/2.0);
            // A single neighbor forms a straight run, rather than a false corner.
            if(links.size()==1){
                double vx=ex-c[0],vz=ez-c[1],t=1000;
                if(vx>1e-8)t=Math.min(t,c[0]/vx);if(vx< -1e-8)t=Math.min(t,(16-c[0])/-vx);
                if(vz>1e-8)t=Math.min(t,c[1]/vz);if(vz< -1e-8)t=Math.min(t,(16-c[1])/-vz);
                if(t<1000)arm(out,s,c[0],c[1],c[0]-vx*t,c[1]-vz*t,s.width,s.height);
            }
        }
        return GridGeometry.valid(out)?new Mesh(out,new long[64]):base(s);
    }
    private static void arm(long[] out,Spec s,double cx,double cz,double ex,double ez,double endWidth,double endHeight){
        double dx=ex-cx,dz=ez-cz,len=sq(dx)+sq(dz);
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            double t=len<1e-9?0:Math.max(0,Math.min(1,((x+.5-cx)*dx+(z+.5-cz)*dz)/len));
            double d=sq(x+.5-cx-t*dx)+sq(z+.5-cz-t*dz);
            double edgeT=t;
            if((ex==0&&x==0)||(ex==16&&x==15)||(ez==0&&z==0)||(ez==16&&z==15))edgeT=1;
            double w=(s.width+(endWidth-s.width)*edgeT)/2,h=s.height+(endHeight-s.height)*edgeT;
            boolean seam=false;
            if(ez!=0&&ez!=16&&((ex==0&&x==0)||(ex==16&&x==15))){if(!centered(z+.5-ez,endWidth/2))continue;seam=true;}
            if(ex!=0&&ex!=16&&((ez==0&&z==0)||(ez==16&&z==15))){if(!centered(x+.5-ex,endWidth/2))continue;seam=true;}
            if(!seam&&d>=w*w)continue;
            for(int y=0;y<16;y++){
                boolean fill=s.kind==BEAM?centered(y+.5-8,h/2):s.kind==RAIL?
                    (y+.5<h&&(y+.5>=h-2||(s.style>0&&Math.abs(y+.5-h*.4)<1)||((t<.22||Math.abs(t-.65)<.12)&&d<2))):y+.5<h;
                if(fill)GridGeometry.set(out,x,y,z,true);
            }
        }
    }
    private static Mesh window(Spec s,List<Neighbor> links){
        boolean left=false,right=false,up=false,down=false;
        for(var n:links){
            if(n.dy>0)up=true;else if(n.dy<0)down=true;
            else if(s.angle%4==0){if(n.dx>0)right=true;else left=true;}
            else{if(n.dz>0)right=true;else left=true;}
        }
        long[] a=new long[64],b=new long[64];int rim=Math.min(6,s.width);
        for(int y=0;y<s.height;y++)for(int u=0;u<16;u++)for(int v=0;v<16;v++){
            boolean frame=(!left&&u<rim)||(!right&&u>=16-rim)||(!down&&y<rim)||(!up&&y>=s.height-rim);
            int x=s.angle%4==0?u:v,z=s.angle%4==0?v:u;
            if(frame&&Math.abs(v+.5-8)<Math.max(2,Math.min(12,s.depth))/2.0)GridGeometry.set(a,x,y,z,true);
            else if(!frame&&Math.abs(v+.5-8)<1)GridGeometry.set(b,x,y,z,true);
        }
        // Align based on the original full outline, not missing shared edges.
        Offset o=offset(s,unshiftedWindow(s));return new Mesh(shift(a,o),shift(b,o));
    }
    private static long[] unshiftedWindow(Spec s){return base(new Spec(s.kind,s.width,s.height,s.depth,s.angle,0,s.style,s.auto)).all();}
}
