package dev.architectura;

import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

public final class PositionedEntity extends BlockEntity {
    public record Geometry(double x,double z,VoxelShape shape){
        public boolean shifted(){return Math.abs(x)>1e-8||Math.abs(z)>1e-8;}
    }
    private BlockState source;
    private int alignment=1;
    private Geometry geometry=new Geometry(0,0,VoxelShapes.fullCube());
    public PositionedEntity(BlockPos pos,BlockState state){super(Architectura.POSITIONED_TYPE,pos,state);}
    public BlockState source(){return source;}
    public int alignment(){return alignment;}
    public Geometry geometry(){return geometry;}
    public static Geometry geometry(BlockState source,int mode,BlockView world,BlockPos pos){
        // Default architecture state represents an isolated shape. Use its
        // actual state-based outline, not the current world's block entity.
        var shape=source.getOutlineShape(world,pos,ShapeContext.absent());
        if(shape.isEmpty())return new Geometry(0,0,shape);
        var b=shape.getBoundingBox();
        var offset=AlignmentMath.offset(b.minX,b.maxX,b.minZ,b.maxZ,mode);
        return new Geometry(offset[0],offset[1],shape.offset(offset[0],0,offset[1]));
    }
    private void rebuild(){
        if(source!=null&&world!=null)geometry=geometry(source,alignment,world,pos);
        else if(source!=null&&source.getBlock() instanceof ArchitecturalBlock a){
            var s=a.localShape(source.get(ArchitecturalBlock.FACING));
            if(!s.isEmpty()){var b=s.getBoundingBox();var d=AlignmentMath.offset(b.minX,b.maxX,b.minZ,b.maxZ,alignment);geometry=new Geometry(d[0],d[1],s.offset(d[0],0,d[1]));}
        }
    }
    public void set(BlockState state,int mode){
        if(!(state.getBlock() instanceof ArchitecturalBlock)||mode<1||mode>5)return;
        source=state;alignment=mode;rebuild();markDirty();
        if(world instanceof ServerWorld s){s.getChunkManager().markForUpdate(pos);UniversalLinks.schedule(world,pos);}
    }
    @Override public void setWorld(net.minecraft.world.World w){super.setWorld(w);rebuild();}
    @Override protected void writeNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.writeNbt(nbt,lookup);
        if(source!=null){nbt.putString("Source",Registries.BLOCK.getId(source.getBlock()).getPath());nbt.putString("Facing",source.get(ArchitecturalBlock.FACING).asString());}
        nbt.putInt("Alignment",alignment);
    }
    @Override protected void readNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.readNbt(nbt,lookup);
        var block=Architectura.BLOCKS.get(nbt.getString("Source"));var dir=Direction.byName(nbt.getString("Facing"));
        source=block==null?null:block.getDefaultState().with(ArchitecturalBlock.FACING,dir!=null&&dir.getAxis().isHorizontal()?dir:Direction.NORTH);
        alignment=Math.max(1,Math.min(5,nbt.getInt("Alignment")));rebuild();
    }
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup){return createNbt(lookup);}
    @Override public BlockEntityUpdateS2CPacket toUpdatePacket(){return BlockEntityUpdateS2CPacket.create(this);}
}
