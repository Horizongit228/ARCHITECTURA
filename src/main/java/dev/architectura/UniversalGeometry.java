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
    public record Boundary(long a,long b,long c,long d){
        public static Boundary read(long[] bits){return new Boundary(bits[0],bits[1],bits[2],bits[3]);}
        public boolean get(int u,int y){int i=u+16*y;long word=switch(i>>>6){case 0->a;case 1->b;case 2->c;default->d;};return (word&(1L<<(i&63)))!=0;}
        public boolean empty(){return (a|b|c|d)==0;}
    }
    public record Neighbor(int dx,int dy,int dz,Spec spec,Boundary fixed){
        public Neighbor(int dx,int dy,int dz,Spec spec){this(dx,dy,dz,spec,null);}
    }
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
            case GUTTER->!glass&&centered(v,Math.max(3,s.width)/2.0)&&y<h&&(y<Math.min(2,h)||!centered(v,Math.max(1,Math.max(3,s.width)-2)/2.0));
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
    private static int family(int k){return k==WALL||k==BORDER?1:k==BEAM?2:k==RAIL?3:k==WINDOW?4:k==GUTTER?5:k==COLUMN?6:0;}
    private static boolean axis(Spec s,int dx,int dz){
        return Math.abs(Math.cos(s.angle*Math.PI/4)*dz-Math.sin(s.angle*Math.PI/4)*dx)<1e-6;
    }
    public static boolean connects(Spec a,Spec b,int dx,int dy,int dz){
        if(!a.auto||!b.auto||family(a.kind)==0||family(a.kind)!=family(b.kind)||Math.abs(dx)>1||Math.abs(dy)>1||Math.abs(dz)>1||(dx==0&&dy==0&&dz==0))return false;
        if(a.kind==COLUMN)return dx==0&&dz==0&&dy!=0&&a.height==16&&b.height==16&&a.style==b.style;
        if(a.kind==WINDOW){
            if(a.angle%4!=b.angle%4||a.angle%2!=0||a.width!=b.width||a.depth!=b.depth||a.height!=b.height||a.style!=0||b.style!=0)return false;
            if(dy!=0)return dx==0&&dz==0&&a.height==16&&a.align<=4&&b.align<=4&&sameWindowPlane(a,b);
            return Math.abs(dx)+Math.abs(dz)==1&&axis(a,dx,dz)&&sameWindowPlane(a,b);
        }
        if(dy!=0||a.align>=5||b.align>=5)return false;
        if(a.kind==RAIL&&a.style!=b.style)return false;
        boolean aa=axis(a,dx,dz),bb=axis(b,dx,dz);
        if(dx!=0&&dz!=0){
            // Corner contacts are only meaningful for diagonal pieces. A
            // perpendicular diagonal can form a turn, not a parallel run.
            return a.align==0&&b.align==0&&(a.angle%2==1&&b.angle%2==1)&&(aa||bb);
        }
        // Side-by-side parallel runs are independent; a perpendicular piece
        // or a straight-to-diagonal transition can connect via the face.
        return aa||bb;
    }
    private static boolean sameWindowPlane(Spec a,Spec b){
        if(a.align>=5||b.align>=5)return false;
        return a.angle%4==0?Math.abs(center(a)[1]-center(b)[1])<1e-8:Math.abs(center(a)[0]-center(b)[0])<1e-8;
    }
    private static double[] center(Spec s){
        var m=base(s);var boxes=GridGeometry.boxes(m.all());int x=16,z=16,X=0,Z=0;
        for(var b:boxes){x=Math.min(x,b.x());z=Math.min(z,b.z());X=Math.max(X,b.X());Z=Math.max(Z,b.Z());}
        return new double[]{(x+X)/2.0,(z+Z)/2.0};
    }
    public static boolean connects(Spec s,Neighbor n){
        if(n.fixed==null)return connects(s,n.spec,n.dx,n.dy,n.dz);
        return s.auto&&n.dy==0&&Math.abs(n.dx)+Math.abs(n.dz)==1&&family(s.kind)==family(n.spec.kind)&&family(s.kind)!=0&&s.align<5&&!n.fixed.empty();
    }
    private static double width(Spec s){return s.kind==GUTTER?Math.max(3,s.width):s.width;}
    private record Port(double x,double z,double width,double height,int dx,int dz,boolean connected,Boundary fixed){}
    private static Port port(Spec s,Neighbor n,double[] c){
        double[] nc=center(n.spec);double ex,ez;
        if(n.dx!=0&&n.dz!=0){ex=n.dx>0?16:0;ez=n.dz>0?16:0;}
        else if(n.dx!=0){ex=n.dx>0?16:0;ez=(c[1]+nc[1])/2;}
        else{ex=(c[0]+nc[0])/2;ez=n.dz>0?16:0;}
        if(n.fixed!=null){
            int min=16,max=0,minY=16,maxY=0;
            for(int y=0;y<16;y++)for(int u=0;u<16;u++)if(n.fixed.get(u,y)){min=Math.min(min,u);max=Math.max(max,u+1);minY=Math.min(minY,y);maxY=Math.max(maxY,y+1);}
            if(n.dx!=0)ez=(min+max)/2.0;else ex=(min+max)/2.0;
            return new Port(ex,ez,max-min,s.kind==BEAM?maxY-minY:maxY,n.dx,n.dz,true,n.fixed);
        }
        return new Port(ex,ez,(width(s)+width(n.spec))/2,(s.height+n.spec.height)/2.0,n.dx,n.dz,true,null);
    }
    private static Port tail(Spec s,double[] c,Port connected){
        double rad=s.angle*Math.PI/4,dx=Math.cos(rad),dz=Math.sin(rad);
        // Keep the unconnected end on the selected axis, not the opposite
        // of a possibly perpendicular neighbor's face.
        if(dx*(connected.x-c[0])+dz*(connected.z-c[1])>=-1e-8){dx=-dx;dz=-dz;}
        double t=1000;
        if(dx>1e-8)t=Math.min(t,(16-c[0])/dx);if(dx< -1e-8)t=Math.min(t,c[0]/-dx);
        if(dz>1e-8)t=Math.min(t,(16-c[1])/dz);if(dz< -1e-8)t=Math.min(t,c[1]/-dz);
        if(t<1e-8||t>=1000)return null;
        return new Port(c[0]+dx*t,c[1]+dz*t,width(s),s.height,0,0,false,null);
    }
    public static Mesh build(Spec s,List<Neighbor> neighbors){
        if(!s.valid())throw new IllegalArgumentException("Invalid preset");
        List<Neighbor> links=new ArrayList<>();for(var n:neighbors)if(connects(s,n))links.add(n);
        if(links.isEmpty())return base(s);
        if(s.kind==WINDOW)return window(s,links);
        if(s.kind==COLUMN)return column(s,links);
        double[] c=center(s);
        List<Port> ports=new ArrayList<>();
        for(var n:links)ports.add(port(s,n,c));
        if(ports.size()==1){Port extra=tail(s,c,ports.get(0));if(extra!=null)ports.add(extra);}
        // Exact native straight profiles do not become rounded or stepped
        // just because another identical piece is adjacent. Face ports are
        // still enforced below for cardinal links to match junction ends.
        boolean straight=links.stream().allMatch(n->n.fixed==null&&n.dy==0&&axis(s,n.dx,n.dz)&&n.spec.width==s.width&&n.spec.height==s.height&&n.spec.align==s.align&&n.spec.style==s.style&&axis(n.spec,n.dx,n.dz));
        long[] out=straight?base(s).solid().clone():new long[64];
        if(s.kind==GUTTER)return gutter(s,c,ports);
        if(!straight)for(var p:ports)arm(out,s,c[0],c[1],p);
        // The entire face is resolved by a common contract, independent
        // of the other local arms or order in which neighbors were placed.
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            boolean claimed=false;
            for(var p:ports)if(p.connected&&cardinalFace(p,x,z))claimed=true;
            if(!claimed)continue;
            for(int y=0;y<16;y++){
                boolean fill=false;
                for(var p:ports)if(p.connected&&cardinalFace(p,x,z)&&(p.fixed!=null?p.fixed.get(p.dx!=0?z:x,y):inPort(p,x,z)&&section(s,y,p.height,false)))fill=true;
                GridGeometry.set(out,x,y,z,fill);
            }
        }
        return GridGeometry.valid(out)?new Mesh(out,new long[64]):base(s);
    }
    public record SmoothPort(double x,double z,double width){}
    public static List<SmoothPort> smoothPorts(Spec s,List<Neighbor> neighbors){
        if(s.align!=0||!(s.kind==WALL||s.kind==BORDER||s.kind==BEAM)||s.width>8||s.width%2!=0)return List.of();
        var links=neighbors.stream().filter(n->connects(s,n)).toList();
        if(links.isEmpty()||links.stream().anyMatch(n->n.fixed!=null||n.spec.align!=0||n.spec.height!=s.height||n.spec.width>8||n.spec.width%2!=0||n.spec.kind!=s.kind))return List.of();
        double[] c=center(s);
        if(Math.abs(c[0]-8)>1e-8||Math.abs(c[1]-8)>1e-8)return List.of();
        List<Port> ports=new ArrayList<>();
        for(var n:links)ports.add(port(s,n,c));
        if(ports.size()==1){var extra=tail(s,c,ports.get(0));if(extra!=null)ports.add(extra);}
        return ports.stream().map(p->new SmoothPort(p.x/16,p.z/16,p.width/16)).toList();
    }
    private static boolean cardinalFace(Port p,int x,int z){
        if(Math.abs(p.dx)+Math.abs(p.dz)!=1)return false;
        return p.dx>0?x==15:p.dx<0?x==0:p.dz>0?z==15:z==0;
    }
    private static boolean inPort(Port p,int x,int z){
        return p.dx!=0?centered(z+.5-p.z,p.width/2):centered(x+.5-p.x,p.width/2);
    }
    private static boolean section(Spec s,int y,double h,boolean post){
        double Y=y+.5;
        return s.kind==BEAM?centered(Y-8,h/2):s.kind==RAIL?
            Y<h&&(Y>=Math.max(0,h-2)||(s.style>0&&Math.abs(Y-h*.4)<1)||post):Y<h;
    }
    private static double parameter(double cx,double cz,Port p,int x,int z){
        double dx=p.x-cx,dz=p.z-cz,len=sq(dx)+sq(dz);
        return len<1e-9?0:Math.max(0,Math.min(1,((x+.5-cx)*dx+(z+.5-cz)*dz)/len));
    }
    private static double distance(double cx,double cz,Port p,int x,int z,double t){
        return sq(x+.5-cx-t*(p.x-cx))+sq(z+.5-cz-t*(p.z-cz));
    }
    private static void arm(long[] out,Spec s,double cx,double cz,Port p){
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            double t=parameter(cx,cz,p,x,z),d=distance(cx,cz,p,x,z,t);
            double w=(width(s)+(p.width-width(s))*t)/2,h=s.height+(p.height-s.height)*t;
            if(d>=w*w)continue;
            for(int y=0;y<16;y++)
                if(section(s,y,h,(t<.22||Math.abs(t-.65)<.12)&&d<2))GridGeometry.set(out,x,y,z,true);
        }
    }
    private static boolean inside(int x,int z){return x>=0&&x<16&&z>=0&&z<16;}
    private static boolean open(Port p,int x,int z,int dx,int dz){
        if(p.connected)return p.dx==dx&&p.dz==dz&&inPort(p,x,z);
        // Unconnected ends of a gutter are deliberately open too.
        return (dx<0&&p.x<1e-7||dx>0&&p.x>16-1e-7)&&centered(z+.5-p.z,p.width/2)
            ||(dz<0&&p.z<1e-7||dz>0&&p.z>16-1e-7)&&centered(x+.5-p.x,p.width/2);
    }
    private static Mesh gutter(Spec s,double[] c,List<Port> ports){
        boolean[][] footprint=new boolean[16][16];
        double[][] heights=new double[16][16];
        for(int x=0;x<16;x++)for(int z=0;z<16;z++)for(var p:ports){
            double t=parameter(c[0],c[1],p,x,z);
            double w=(width(s)+(p.width-width(s))*t)/2;
            if(distance(c[0],c[1],p,x,z,t)<w*w){footprint[x][z]=true;heights[x][z]=Math.max(heights[x][z],s.height+(p.height-s.height)*t);}
        }
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            boolean claimed=false,fill=false;double h=0;
            for(var p:ports)if(p.connected&&cardinalFace(p,x,z)){claimed=true;if(inPort(p,x,z)){fill=true;h=Math.max(h,p.height);}}
            if(claimed){footprint[x][z]=fill;heights[x][z]=h;}
        }
        long[] out=new long[64];
        for(int x=0;x<16;x++)for(int z=0;z<16;z++)if(footprint[x][z]){
            boolean wall=false;
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int X=x+d[0],Z=z+d[1];
                if(inside(X,Z)){if(!footprint[X][Z])wall=true;}
                else{
                    boolean opening=false;for(var p:ports)if(open(p,x,z,d[0],d[1]))opening=true;
                    if(!opening)wall=true;
                }
            }
            // Canonical connected cross section overrides neighboring arms.
            boolean seam=false,rim=false;
            for(var p:ports)if(p.connected&&cardinalFace(p,x,z)&&inPort(p,x,z)){
                seam=true;double lateral=p.dx!=0?z+.5-p.z:x+.5-p.x;
                if(!centered(lateral,Math.max(1,p.width-2)/2))rim=true;
            }
            if(seam)wall=rim;
            for(int y=0;y<16;y++)if(y+.5<heights[x][z]&&(y<2||wall))GridGeometry.set(out,x,y,z,true);
        }
        for(var p:ports)if(p.fixed!=null)for(int y=0;y<16;y++)for(int u=0;u<16;u++){
            int x=p.dx>0?15:p.dx<0?0:u,z=p.dz>0?15:p.dz<0?0:u;
            GridGeometry.set(out,x,y,z,p.fixed.get(u,y));
        }
        return GridGeometry.valid(out)?new Mesh(out,new long[64]):base(s);
    }
    private static Mesh column(Spec s,List<Neighbor> links){
        double[] c=center(s);double[] bottom={c[0],c[1],s.width},top=bottom.clone();
        for(var n:links){
            var nc=center(n.spec);double[] end={(c[0]+nc[0])/2,(c[1]+nc[1])/2,(s.width+n.spec.width)/2.0};
            if(n.dy<0)bottom=end;else top=end;
        }
        long[] out=new long[64];
        for(int y=0;y<16;y++){
            double t=y<=7?y/7.0:(15-y)/7.0;double[] end=y<=7?bottom:top;
            double cx=end[0]+(c[0]-end[0])*t,cz=end[1]+(c[1]-end[1])*t,w=(end[2]+(s.width-end[2])*t)/2;
            for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                double X=x+.5-cx,Z=z+.5-cz;
                // Square and diamond sections use world axes at the seam.
                boolean fill=s.style==0?sq(X)+sq(Z)<=sq(w):s.style==1?centered(X,w)&&centered(Z,w):Math.abs(X)+Math.abs(Z)<w*1.35;
                if(fill)GridGeometry.set(out,x,y,z,true);
            }
        }
        return GridGeometry.valid(out)?new Mesh(out,new long[64]):base(s);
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
