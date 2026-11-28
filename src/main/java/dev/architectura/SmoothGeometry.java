package dev.architectura;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;

/** Convex polygon clipping and extrusion. Rendering geometry is independent
 * of the conservative voxel selection/collision mesh. */
public final class SmoothGeometry {
    private SmoothGeometry(){}
    public record V(double x,double y,double z){
        V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double dot(V b){return x*b.x+y*b.y+z*b.z;}
        V scale(double k){return new V(x*k,y*k,z*k);}
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
    }
    public record Face(List<V> points,V normal){}
    private record P(double a,double b){}
    private static List<P> clip(List<P> in,double A,double B,double C){
        List<P> out=new ArrayList<>();
        if(in.isEmpty())return out;
        P prev=in.get(in.size()-1);double pv=A*prev.a+B*prev.b+C;
        for(P next:in){
            double nv=A*next.a+B*next.b+C;
            if((pv>=-1e-9)!=(nv>=-1e-9)){
                double t=pv/(pv-nv);out.add(new P(prev.a+(next.a-prev.a)*t,prev.b+(next.b-prev.b)*t));
            }
            if(nv>=-1e-9)out.add(next);
            prev=next;pv=nv;
        }
        return out;
    }
    private static void face(List<Face> out,List<V> vertices,V center){
        List<V> clean=new ArrayList<>();
        for(V v:vertices)if(clean.isEmpty()||v.sub(clean.get(clean.size()-1)).dot(v.sub(clean.get(clean.size()-1)))>1e-12)clean.add(v);
        if(clean.size()>1&&clean.get(0).sub(clean.get(clean.size()-1)).dot(clean.get(0).sub(clean.get(clean.size()-1)))<1e-12)clean.remove(clean.size()-1);
        if(clean.size()<3)return;
        V a=clean.get(0),n=new V(0,0,0);
        for(int i=1;i+1<clean.size();i++)n=n.add(clean.get(i).sub(a).cross(clean.get(i+1).sub(a)));
        double len=Math.sqrt(n.dot(n));if(len<1e-10)return;
        if(n.dot(a.sub(center))<0){java.util.Collections.reverse(clean);n=n.scale(-1);}
        out.add(new Face(List.copyOf(clean),n.scale(1/len)));
    }
    private static List<Face> prism(List<V> a,List<V> b){
        List<Face> out=new ArrayList<>();V center=new V(0,0,0);
        for(V v:a)center=center.add(v);for(V v:b)center=center.add(v);center=center.scale(1.0/(a.size()+b.size()));
        face(out,a,center);face(out,b,center);
        for(int i=0;i<a.size();i++){int j=(i+1)%a.size();face(out,List.of(a.get(i),a.get(j),b.get(j),b.get(i)),center);}
        return List.copyOf(out);
    }
    public static List<Face> mesh(UniversalGeometry.Spec s,UniversalGeometry.Mesh mesh,List<UniversalGeometry.Neighbor> neighbors){
        if(s==null)return List.of();
        var base=mesh(s,mesh);
        if(!base.isEmpty())return base;
        var ports=UniversalGeometry.smoothPorts(s,neighbors);
        if(ports.isEmpty()||!Arrays.equals(mesh.solid(),UniversalGeometry.build(s,neighbors).solid()))return List.of();
        return SmoothJunctions.mesh(s,ports);
    }
    public static List<Face> mesh(UniversalGeometry.Spec s,UniversalGeometry.Mesh mesh){
        if(s==null||s.align()!=0||GridGeometry.count(mesh.glass())!=0)return List.of();
        boolean diag=s.angle()%2==1&&(s.kind()==UniversalGeometry.WALL||s.kind()==UniversalGeometry.BORDER||s.kind()==UniversalGeometry.BEAM);
        boolean roof=s.kind()==UniversalGeometry.ROOF&&s.angle()%2==0;
        boolean column=s.kind()==UniversalGeometry.COLUMN&&s.style()==0;
        if(!diag&&!roof&&!column)return List.of();
        if(!Arrays.equals(mesh.solid(),UniversalGeometry.base(s).solid()))return List.of();
        double angle=s.angle()*Math.PI/4,c=Math.cos(angle),sn=Math.sin(angle);
        if(column){
            List<V> a=new ArrayList<>(),b=new ArrayList<>();double radius=s.width()/32.0;
            for(int i=0;i<32;i++){
                double theta=2*Math.PI*i/32,x=.5+radius*Math.cos(theta),z=.5+radius*Math.sin(theta);
                a.add(new V(x,0,z));b.add(new V(x,s.height()/16.0,z));
            }
            return prism(a,b);
        }
        if(diag){
            double w=s.width()/32.0;
            List<P> poly=List.of(new P(0,0),new P(1,0),new P(1,1),new P(0,1));
            poly=clip(poly,-sn,c,w+(sn-c)/2);poly=clip(poly,sn,-c,w-(sn-c)/2);
            double low=s.kind()==UniversalGeometry.BEAM?(16-s.height())/32.0:0,high=low+s.height()/16.0;
            return prism(poly.stream().map(p->new V(p.a,low,p.b)).toList(),poly.stream().map(p->new V(p.a,high,p.b)).toList());
        }
        double h=s.height()/16.0,th=s.width()/16.0,half=s.depth()/32.0;
        List<P> profile=List.of(new P(0,0),new P(1,0),new P(1,1),new P(0,1));
        boolean reverse=s.style()%2==1;
        double slope=reverse?-h:h,intercept=reverse?h:0;
        profile=clip(profile,slope,-1,intercept);
        if(s.style()>=2)profile=clip(profile,-slope,1,th-intercept);
        return prism(profile.stream().map(p->roofVertex(-half,p,c,sn)).toList(),profile.stream().map(p->roofVertex(half,p,c,sn)).toList());
    }
    private static V roofVertex(double u,P p,double c,double sn){
        double v=p.a-.5;return new V(.5+u*c-v*sn,p.b,.5+u*sn+v*c);
    }
}
