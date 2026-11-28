package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.List;

public final class UniversalPlacement {
    private UniversalPlacement(){}
    public record Change(BlockPos pos,UniversalGeometry.Mesh mesh,VoxelShape shape,long[] added){}
    public record Plan(UniversalGeometry.Mesh mesh,VoxelShape shape,List<Change> changes){}
    public static Plan calculate(World world,BlockPos pos,UniversalGeometry.Spec spec){
        var neighbors=UniversalLinks.neighbors(world,pos);
        var mesh=UniversalGeometry.build(spec,neighbors);
        List<Change> changes=new ArrayList<>();
        for(var n:neighbors){
            var q=pos.add(n.dx(),n.dy(),n.dz());
            if(n.fixed()!=null||!(world.getBlockEntity(q) instanceof ConstructorEntity e)||e.spec()==null)continue;
            var old=world.getBlockEntity(pos) instanceof ConstructorEntity existing?existing.spec():null;
            if(!UniversalGeometry.connects(spec,n)&&(old==null||!UniversalGeometry.connects(old,n)))continue;
            var links=new ArrayList<>(UniversalLinks.neighbors(world,q));
            links.removeIf(l->l.dx()==-n.dx()&&l.dy()==-n.dy()&&l.dz()==-n.dz());
            if(spec!=null)links.add(new UniversalGeometry.Neighbor(-n.dx(),-n.dy(),-n.dz(),spec));
            var next=UniversalGeometry.build(n.spec(),links);
            if(e.sameMesh(next))continue;
            long[] added=next.all(),previous=e.grid();
            for(int i=0;i<added.length;i++)added[i]&=~previous[i];
            changes.add(new Change(q,next,ConstructorEntity.collision(next.all()),added));
        }
        return new Plan(mesh,ConstructorEntity.collision(mesh.all()),List.copyOf(changes));
    }
    public static boolean allowed(World world,PlayerEntity player,BlockPos pos,Plan plan,boolean replacing){
        if(!world.isChunkLoaded(pos)||world.isOutOfHeightLimit(pos)||!world.getWorldBorder().contains(pos)
            ||!player.canModifyAt(world,pos)||(!replacing&&!world.getBlockState(pos).isAir()))return false;
        if(replacing&&world.getBlockEntity(pos) instanceof ConstructorEntity existing){
            long[] delta=plan.mesh().all(),old=existing.grid();
            for(int i=0;i<delta.length;i++)delta[i]&=~old[i];
            if(!clear(world,pos,delta))return false;
        }else if(!world.doesNotIntersectEntities(null,plan.shape().offset(pos.getX(),pos.getY(),pos.getZ())))return false;
        for(var c:plan.changes())if(!player.canModifyAt(world,c.pos())||!clear(world,c.pos(),c.added()))return false;
        return true;
    }
    private static boolean clear(World world,BlockPos pos,long[] delta){
        return !GridGeometry.valid(delta)||world.doesNotIntersectEntities(null,ConstructorEntity.collision(delta).offset(pos.getX(),pos.getY(),pos.getZ()));
    }
    public static void applyNeighbors(World world,Plan plan){
        if(world.isClient)return;
        for(var c:plan.changes())if(world.getBlockEntity(c.pos()) instanceof ConstructorEntity e)e.applyLinkedMesh(c.mesh());
    }
}
