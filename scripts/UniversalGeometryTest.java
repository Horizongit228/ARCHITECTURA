import dev.architectura.UniversalGeometry;
import dev.architectura.GridGeometry;
import java.util.List;
public class UniversalGeometryTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static UniversalGeometry.Spec s(int kind,int angle,int align,int width,int height){return new UniversalGeometry.Spec(kind,width,height,8,angle,align,0,true);}
    public static void main(String[] args){
        for(int k=0;k<UniversalGeometry.KINDS.length;k++)for(int angle=0;angle<8;angle++)for(int align=0;align<7;align++){
            var p=s(k,angle,align,4,12);var m=UniversalGeometry.base(p);
            check(GridGeometry.valid(m.all()),"empty "+k);
            for(int i=0;i<64;i++)check((m.solid()[i]&m.glass()[i])==0,"overlap");
            check(p.equals(UniversalGeometry.Spec.read(p.data())),"codec");
            check(p.equals(p.rotate(8)),"rotation");
        }
        var a=s(0,0,0,4,16);var b=s(0,1,0,4,16);
        check(UniversalGeometry.connects(a,b,1,0,0)&&UniversalGeometry.connects(b,a,-1,0,0),"mixed join");
        check(!UniversalGeometry.connects(a,b,1,0,1),"false diagonal");
        var m=UniversalGeometry.build(a,List.of(new UniversalGeometry.Neighbor(1,0,0,b),new UniversalGeometry.Neighbor(0,0,1,s(0,2,0,4,16))));
        check(GridGeometry.get(m.solid(),15,5,7)&&GridGeometry.get(m.solid(),7,5,15),"corner ends");
        var window=s(5,0,0,2,16);
        var w=UniversalGeometry.build(window,List.of(new UniversalGeometry.Neighbor(1,0,0,window)));
        check(!GridGeometry.get(w.solid(),15,8,7)&&GridGeometry.get(w.glass(),15,8,7),"window seam");
        var thick=s(2,0,0,8,8);var thin=s(2,0,0,2,2);
        var t=UniversalGeometry.build(thick,List.of(new UniversalGeometry.Neighbor(1,0,0,thin)));
        var u=UniversalGeometry.build(thin,List.of(new UniversalGeometry.Neighbor(-1,0,0,thick)));
        for(int y=0;y<16;y++)for(int z=0;z<16;z++)check(GridGeometry.get(t.solid(),15,y,z)==GridGeometry.get(u.solid(),0,y,z),"beam seam");
        for(int width=1;width<=16;width++){
            var wall=s(0,0,0,width,16);
            check(GridGeometry.count(UniversalGeometry.base(wall).all())==width*16*16,"exact wall width "+width);
        }
        var diag=s(0,1,0,6,16);
        var straight=UniversalGeometry.build(diag,List.of(new UniversalGeometry.Neighbor(1,0,1,diag),new UniversalGeometry.Neighbor(-1,0,-1,diag)));
        check(java.util.Arrays.equals(straight.solid(),UniversalGeometry.base(diag).solid()),"straight diagonal stable");
        for(int kind=13;kind<UniversalGeometry.KINDS.length;kind++)check(GridGeometry.valid(UniversalGeometry.base(UniversalGeometry.Spec.preset(kind)).all()),"new kind "+kind);
        // Parallel walls may stand next to each other without growing teeth.
        check(!UniversalGeometry.connects(a,a,0,0,1),"parallel false join");
        var turn=s(0,2,0,4,16);
        check(UniversalGeometry.connects(a,turn,1,0,0),"perpendicular face turn");
        var north=s(0,0,1,4,16);var south=s(0,0,3,6,12);
        seam(north,south,1,0);
        // Every pair of odd/even widths and unequal heights agrees at an
        // east/west shared face. Additional perpendicular branches cannot
        // change its central seam.
        for(int k:new int[]{0,2,4,6,14})for(int w1=3;w1<=10;w1++)for(int w2=3;w2<=10;w2++){
            var p=s(k,0,0,w1,8);var q=s(k,2,0,w2,12);
            seam(p,q,1,0);
            seam(q,p,0,1);
        }
        var gutter=s(14,0,0,6,4);var cross=s(14,2,0,6,4);
        var elbow=UniversalGeometry.build(gutter,List.of(new UniversalGeometry.Neighbor(-1,0,0,gutter),new UniversalGeometry.Neighbor(0,0,1,cross)));
        check(GridGeometry.get(elbow.solid(),7,0,7)&&!GridGeometry.get(elbow.solid(),7,3,7),"gutter center open");
        check(!GridGeometry.get(elbow.solid(),0,3,7)&&!GridGeometry.get(elbow.solid(),7,3,15),"gutter ends open");
        var c1=s(3,0,0,10,16);var c2=s(3,0,0,6,16);
        var ctop=UniversalGeometry.build(c1,List.of(new UniversalGeometry.Neighbor(0,1,0,c2)));
        var cbot=UniversalGeometry.build(c2,List.of(new UniversalGeometry.Neighbor(0,-1,0,c1)));
        for(int x=0;x<16;x++)for(int z=0;z<16;z++)check(GridGeometry.get(ctop.solid(),x,15,z)==GridGeometry.get(cbot.solid(),x,0,z),"column seam");
        var links=List.of(new UniversalGeometry.Neighbor(1,0,0,a),new UniversalGeometry.Neighbor(0,0,1,turn));
        var reverse=List.of(links.get(1),links.get(0));
        check(java.util.Arrays.equals(UniversalGeometry.build(a,links).solid(),UniversalGeometry.build(a,reverse).solid()),"order invariant");
        var disabled=new UniversalGeometry.Spec(0,4,16,16,0,0,0,false);
        check(!UniversalGeometry.connects(a,disabled,1,0,0),"disabled connection");
        long[] fixedBits=new long[4];
        for(int y=0;y<6;y++)for(int cell=2;cell<5;cell++){int i=cell+16*y;fixedBits[i>>>6]|=1L<<(i&63);}
        var fixed=UniversalGeometry.Boundary.read(fixedBits);
        var adapted=UniversalGeometry.build(a,List.of(new UniversalGeometry.Neighbor(1,0,0,a,fixed)));
        for(int y=0;y<16;y++)for(int z=0;z<16;z++)check(GridGeometry.get(adapted.solid(),15,y,z)==fixed.get(z,y),"legacy exact face");
        for(int k:new int[]{0,2,4,7})for(int a2=0;a2<8;a2++){
            if(k==7?a2%2!=0:a2%2==0)continue;
            var spec=s(k,a2,0,4,12);
            var faces=dev.architectura.SmoothGeometry.mesh(spec,UniversalGeometry.base(spec));
            check(!faces.isEmpty(),"smooth mesh "+k);
            boolean sloped=false;
            for(var face:faces){
                var normal=face.normal();
                check(Math.abs(normal.x()*normal.x()+normal.y()*normal.y()+normal.z()*normal.z()-1)<1e-8,"unit normal");
                if(Math.abs(normal.x())>.01&&Math.abs(normal.x())<.99||Math.abs(normal.y())>.01&&Math.abs(normal.y())<.99)sloped=true;
                for(var v:face.points())check(v.x()>=-1e-8&&v.x()<=1+1e-8&&v.y()>=-1e-8&&v.y()<=1+1e-8&&v.z()>=-1e-8&&v.z()<=1+1e-8,"bounded polygon");
            }
            check(sloped,"non-axis-aligned surface");
        }
        var round=s(3,0,0,10,16);
        check(dev.architectura.SmoothGeometry.mesh(round,UniversalGeometry.base(round)).size()==34,"32-sided column");
        var d1=s(0,1,0,4,16);var d2=s(0,3,0,4,16);
        var cornerLinks=List.of(new UniversalGeometry.Neighbor(-1,0,-1,d1),new UniversalGeometry.Neighbor(1,0,-1,d2));
        var cornerMesh=UniversalGeometry.build(d1,cornerLinks);
        var smoothCorner=dev.architectura.SmoothGeometry.mesh(d1,cornerMesh,cornerLinks);
        check(!smoothCorner.isEmpty(),"diagonal corner smooth");
        check(smoothCorner.stream().anyMatch(face->Math.abs(face.normal().x())>.1&&Math.abs(face.normal().z())>.1),"diagonal corner angled faces");
        for(var face:smoothCorner)for(var v:face.points())check(v.x()>=0&&v.x()<=1&&v.z()>=0&&v.z()<=1,"corner bounds");
        var mixed=List.of(new UniversalGeometry.Neighbor(-1,0,0,a),new UniversalGeometry.Neighbor(1,0,1,d1));
        check(!dev.architectura.SmoothGeometry.mesh(d1,UniversalGeometry.build(d1,mixed),mixed).isEmpty(),"straight to diagonal smooth");
        System.out.println("Smooth polygon geometry tests passed");
        System.out.println("Advanced seam, gutter, vertical column and topology tests passed");
        System.out.println("Universal parametric geometry tests passed");
    }
    private static void seam(UniversalGeometry.Spec a,UniversalGeometry.Spec b,int dx,int dz){
        check(UniversalGeometry.connects(a,b,dx,0,dz),"expected link");
        var one=UniversalGeometry.build(a,List.of(new UniversalGeometry.Neighbor(dx,0,dz,b)));
        var two=UniversalGeometry.build(b,List.of(new UniversalGeometry.Neighbor(-dx,0,-dz,a)));
        int count=0;
        for(int y=0;y<16;y++)for(int p=0;p<16;p++){
            boolean u=GridGeometry.get(one.solid(),dx==1?15:p,y,dz==1?15:p);
            boolean v=GridGeometry.get(two.solid(),dx==1?0:p,y,dz==1?0:p);
            check(u==v,"shared seam "+a.kind()+" "+a.width()+"/"+b.width()+" y="+y+" p="+p);
            if(u)count++;
        }
        check(count>0,"empty seam");
    }
}
