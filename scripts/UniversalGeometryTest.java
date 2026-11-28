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
        var m=UniversalGeometry.build(a,List.of(new UniversalGeometry.Neighbor(1,0,0,b),new UniversalGeometry.Neighbor(0,0,1,a)));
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
        System.out.println("Universal parametric geometry tests passed");
    }
}
