package dev.architectura;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

final class JoinGeometry {
    private static final Map<String,Map<String,int[][]>> DATA;
    static {
        try(var reader=new InputStreamReader(Objects.requireNonNull(JoinGeometry.class.getResourceAsStream("/architectura_joins.json")),StandardCharsets.UTF_8)){
            DATA=new Gson().fromJson(reader,new TypeToken<Map<String,Map<String,int[][]>>>(){}.getType());
        }catch(Exception e){throw new IllegalStateException("Cannot read join geometry",e);}
    }
    static VoxelShape shape(String id,String variant,int turns){
        VoxelShape out=VoxelShapes.empty();
        for(int[] b:DATA.get(id).get(variant)){
            int x=b[0],y=b[1],z=b[2],X=b[3],Y=b[4],Z=b[5];
            for(int i=0;i<turns;i++){int nx=16-Z,nX=16-z;z=x;Z=X;x=nx;X=nX;}
            out=VoxelShapes.union(out,VoxelShapes.cuboid(x/16.0,y/16.0,z/16.0,X/16.0,Y/16.0,Z/16.0));
        }
        return out;
    }
}
