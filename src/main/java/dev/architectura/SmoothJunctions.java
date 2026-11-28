package dev.architectura;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import static dev.architectura.SmoothGeometry.*;

public final class SmoothJunctions {
    private SmoothJunctions(){}
    private record P(double x,double z){}
    private record Edge(P a,P b){
        double z(double x){return a.z+(b.z-a.z)*(x-a.x)/(b.x-a.x);}
    }
    private static Area polygon(P... points){
        Path2D.Double p=new Path2D.Double();p.moveTo(points[0].x,points[0].z);
        for(int i=1;i<points.length;i++)p.lineTo(points[i].x,points[i].z);
        p.closePath();return new Area(p);
    }
    static Area footprint(UniversalGeometry.Spec s,List<UniversalGeometry.SmoothPort> ports){
        Area result=new Area();double w=s.width()/32.0;
        for(var p:ports){
            double dx=p.x()-.5,dz=p.z()-.5,len=Math.hypot(dx,dz);
            if(len<1e-8)continue;
            dx/=len;dz/=len;double nx=-dz,nz=dx;
            double end=p.width()/2;
            boolean corner=(p.x()<1e-8||p.x()>1-1e-8)&&(p.z()<1e-8||p.z()>1-1e-8);
            // Extend a diagonal arm past the corner, then clip to the cell.
            // Cardinal ends remain exactly on their shared face.
            double ex=p.x()+(corner?dx*end:0),ez=p.z()+(corner?dz*end:0);
            double sx=.5-dx*w,sz=.5-dz*w;
            result.add(polygon(new P(sx+nx*w,sz+nz*w),new P(ex+nx*end,ez+nz*end),
                new P(ex-nx*end,ez-nz*end),new P(sx-nx*w,sz-nz*w)));
        }
        result.intersect(new Area(new Rectangle2D.Double(0,0,1,1)));
        return result;
    }
    private static List<Edge> edges(Area area){
        List<Edge> edges=new ArrayList<>();double[] v=new double[6];P start=null,last=null;
        for(PathIterator i=area.getPathIterator(null);!i.isDone();i.next()){
            int k=i.currentSegment(v);
            if(k==PathIterator.SEG_MOVETO){start=last=new P(v[0],v[1]);}
            else if(k==PathIterator.SEG_LINETO){P next=new P(v[0],v[1]);if(Math.hypot(next.x-last.x,next.z-last.z)>1e-8)edges.add(new Edge(last,next));last=next;}
            else if(k==PathIterator.SEG_CLOSE&&start!=null&&Math.hypot(start.x-last.x,start.z-last.z)>1e-8)edges.add(new Edge(last,start));
        }
        return edges;
    }
    private static V v(double x,double y,double z){return new V(Math.max(0,Math.min(1,x)),y,Math.max(0,Math.min(1,z)));}
    public static List<Face> mesh(UniversalGeometry.Spec s,List<UniversalGeometry.SmoothPort> ports){
        if(ports.isEmpty())return List.of();Area area=footprint(s,ports);var edges=edges(area);
        List<Face> out=new ArrayList<>();TreeSet<Double> xs=new TreeSet<>();
        double lo=s.kind()==UniversalGeometry.BEAM?(16-s.height())/32.0:0,hi=lo+s.height()/16.0;
        for(var e:edges){
            xs.add(e.a.x);xs.add(e.b.x);
            double dx=e.b.x-e.a.x,dz=e.b.z-e.a.z,l=Math.hypot(dx,dz),nx=-dz/l,nz=dx/l;
            if(area.contains((e.a.x+e.b.x)/2+nx*1e-6,(e.a.z+e.b.z)/2+nz*1e-6)){nx=-nx;nz=-nz;}
            out.add(new Face(List.of(v(e.a.x,lo,e.a.z),v(e.b.x,lo,e.b.z),v(e.b.x,hi,e.b.z),v(e.a.x,hi,e.a.z)),new V(nx,0,nz)));
        }
        var xList=new ArrayList<>(xs);
        for(int i=0;i+1<xList.size();i++){
            double x=xList.get(i),X=xList.get(i+1);if(X-x<1e-8)continue;double mid=(x+X)/2;
            var hits=edges.stream().filter(e->mid>Math.min(e.a.x,e.b.x)&&mid<Math.max(e.a.x,e.b.x)).sorted(java.util.Comparator.comparingDouble(e->e.z(mid))).toList();
            for(int j=0;j+1<hits.size();j++){
                var a=hits.get(j);var b=hits.get(j+1);
                if(!area.contains(mid,(a.z(mid)+b.z(mid))/2))continue;
                double z=a.z(x),Z=a.z(X),w=b.z(x),W=b.z(X);
                out.add(new Face(List.of(v(x,hi,z),v(x,hi,w),v(X,hi,W),v(X,hi,Z)),new V(0,1,0)));
                out.add(new Face(List.of(v(x,lo,z),v(X,lo,Z),v(X,lo,W),v(x,lo,w)),new V(0,-1,0)));
            }
        }
        return List.copyOf(out);
    }
}
