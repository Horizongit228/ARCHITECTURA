package dev.architectura;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.shape.VoxelShape;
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
            else if(y==0&&Math.abs(x)+Math.abs(z)==1){var fixed=fixedNeighbor(world,p,x,z);if(fixed!=null)out.add(fixed);}
        }
        return out;
    }
    private static UniversalGeometry.Neighbor fixedNeighbor(BlockView world,BlockPos pos,int dx,int dz){
        BlockState state=world.getBlockState(pos);
        VoxelShape shape;
        if(world.getBlockEntity(pos) instanceof PositionedEntity e&&e.source()!=null){state=e.source();shape=e.geometry().shape();}
        else if(state.getBlock() instanceof ArchitecturalBlock)shape=state.getOutlineShape(world,pos,ShapeContext.absent());
        else return null;
        if(!(state.getBlock() instanceof ArchitecturalBlock block)||shape.isEmpty())return null;
        int kind=switch(block.shapeId()){
            case "thin_wall","panel","thick_wall","garden_wall","wall_half","wall_screen","diagonal_wall","diagonal_panel"->UniversalGeometry.WALL;
            case "stone_border","diagonal_border"->UniversalGeometry.BORDER;
            case "beam","beam_thick","beam_slim","beam_reinforced","tie_beam","diagonal_beam"->UniversalGeometry.BEAM;
            case "railing","double_railing","bridge_railing","handrail"->UniversalGeometry.RAIL;
            case "gutter"->UniversalGeometry.GUTTER;
            default->-1;
        };
        if(kind<0)return null;
        long[] bits=new long[4];
        var boxes=shape.getBoundingBoxes();
        double edge=dx>0||dz>0?1.0/32:31.0/32;
        for(int y=0;y<16;y++)for(int u=0;u<16;u++){
            double a=(u+.5)/16,b=(y+.5)/16;
            double X=dx!=0?edge:a,Z=dz!=0?edge:a;
            boolean found=false;
            for(var box:boxes)if(X>=box.minX&&X<box.maxX&&b>=box.minY&&b<box.maxY&&Z>=box.minZ&&Z<box.maxZ){found=true;break;}
            if(found){int i=u+16*y;bits[i>>>6]|=1L<<(i&63);}
        }
        var boundary=UniversalGeometry.Boundary.read(bits);
        if(boundary.empty())return null;
        return new UniversalGeometry.Neighbor(dx,0,dz,UniversalGeometry.Spec.preset(kind),boundary);
    }
    public static void schedule(World world,BlockPos pos){
        if(world.isClient)return;
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            BlockPos p=pos.add(x,y,z);if(world.isChunkLoaded(p)&&world.getBlockState(p).isOf(Architectura.CONSTRUCTOR))
                world.scheduleBlockTick(p,Architectura.CONSTRUCTOR,1);
        }
    }
}
