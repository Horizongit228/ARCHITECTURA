package dev.architectura;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.BlockView;
import java.util.ArrayList;
import java.util.List;

public final class UniversalLinks {
    private UniversalLinks(){}
    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((world,chunk)->{
            for(var entry:chunk.getBlockEntities().entrySet())if(entry.getValue() instanceof ConstructorEntity)schedule(world,entry.getKey());
        });
    }
    public static List<UniversalGeometry.Neighbor> neighbors(BlockView world,BlockPos pos){
        List<UniversalGeometry.Neighbor> out=new ArrayList<>();
        if(world==null)return out;
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            if(x==0&&y==0&&z==0)continue;
            BlockPos p=pos.add(x,y,z);
            if(world instanceof World w&&!w.isChunkLoaded(p))continue;
            if(world.getBlockEntity(p) instanceof ConstructorEntity e&&e.spec()!=null)
                out.add(new UniversalGeometry.Neighbor(x,y,z,e.spec()));
        }
        return out;
    }
    public static void schedule(World world,BlockPos pos){
        if(world.isClient)return;
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            BlockPos p=pos.add(x,y,z);if(world.isChunkLoaded(p)&&world.getBlockState(p).isOf(Architectura.CONSTRUCTOR))
                world.scheduleBlockTick(p,Architectura.CONSTRUCTOR,1);
        }
    }
}
