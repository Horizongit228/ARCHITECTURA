import dev.architectura.GridGeometry;
import java.util.Arrays;
import java.util.Random;
public class GridGeometryTest {
    public static void main(String[] args){
        long[] full=GridGeometry.full();
        if(GridGeometry.count(full)!=4096||GridGeometry.boxes(full).size()!=1||GridGeometry.faces(full).size()!=6)throw new AssertionError("full cube");
        long[] pair=new long[64];GridGeometry.set(pair,0,0,0,true);GridGeometry.set(pair,1,0,0,true);
        if(GridGeometry.faces(pair).size()!=6||GridGeometry.boxes(pair).size()!=1)throw new AssertionError("internal faces");
        Random rng=new Random(31);
        for(int t=0;t<16;t++){
            long[] a=new long[64];for(int i=0;i<600;i++)GridGeometry.set(a,rng.nextInt(16),rng.nextInt(16),rng.nextInt(16),true);
            long[] restored=new long[64];for(var b:GridGeometry.boxes(a))for(int x=b.x();x<b.X();x++)for(int y=b.y();y<b.Y();y++)for(int z=b.z();z<b.Z();z++){
                if(GridGeometry.get(restored,x,y,z))throw new AssertionError("overlap");GridGeometry.set(restored,x,y,z,true);}
            if(!Arrays.equals(a,restored))throw new AssertionError("collision");
            int surface=0;for(int x=0;x<16;x++)for(int y=0;y<16;y++)for(int z=0;z<16;z++)if(GridGeometry.get(a,x,y,z))
                for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}})if(!GridGeometry.get(a,x+d[0],y+d[1],z+d[2]))surface++;
            int mesh=GridGeometry.faces(a).stream().mapToInt(f->(f.U()-f.u())*(f.V()-f.v())).sum();
            if(surface!=mesh)throw new AssertionError("mesh coverage");
            long[] r=a;for(int i=0;i<4;i++)r=GridGeometry.rotate(r);
            if(!Arrays.equals(a,r)||!Arrays.equals(a,GridGeometry.mirror(GridGeometry.mirror(a))))throw new AssertionError("transforms");
        }
        System.out.println("Constructor geometry tests passed");
    }
}
