package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import java.util.List;

public final class ConstructorEntity extends BlockEntity {
    private long[] grid=GridGeometry.full();
    private Identifier material=Identifier.ofVanilla("stone");
    private VoxelShape shape=VoxelShapes.fullCube();
    private List<GridGeometry.Face> faces=GridGeometry.faces(grid);
    public ConstructorEntity(BlockPos pos,BlockState state){super(Architectura.CONSTRUCTOR_TYPE,pos,state);}
    public long[] grid(){return grid.clone();}
    public Identifier material(){return material;}
    public Block materialBlock(){
        Block b=Registries.BLOCK.get(material);
        return b==Blocks.AIR||b==Architectura.CONSTRUCTOR||b==Architectura.CELL||b==Architectura.POSITIONED?Blocks.STONE:b;
    }
    public VoxelShape shape(){return shape;}
    public List<GridGeometry.Face> faces(){return faces;}
    public static VoxelShape collision(long[] grid){
        VoxelShape out=VoxelShapes.empty();
        for(var b:GridGeometry.boxes(grid))out=VoxelShapes.union(out,VoxelShapes.cuboid(b.x()/16.0,b.y()/16.0,b.z()/16.0,b.X()/16.0,b.Y()/16.0,b.Z()/16.0));
        return out.simplify();
    }
    private void rebuild(){shape=collision(grid);faces=GridGeometry.faces(grid);}
    public void edit(long[] next,Identifier texture){
        if(!GridGeometry.valid(next))return;
        if(!java.util.Arrays.equals(grid,next)){grid=next.clone();rebuild();}
        material=texture;markDirty();
        if(world instanceof ServerWorld server){
            server.getChunkManager().markForUpdate(pos);
            server.updateNeighbors(pos,getCachedState().getBlock());
        }
    }
    @Override protected void writeNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.writeNbt(nbt,lookup);nbt.putLongArray("Grid",grid);nbt.putString("Material",material.toString());
    }
    @Override protected void readNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.readNbt(nbt,lookup);
        long[] a=nbt.getLongArray("Grid");grid=GridGeometry.valid(a)?a:GridGeometry.full();
        Identifier id=Identifier.tryParse(nbt.getString("Material"));
        material=id!=null&&Registries.BLOCK.containsId(id)?id:Identifier.ofVanilla("stone");rebuild();
    }
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup){return createNbt(lookup);}
    @Override public BlockEntityUpdateS2CPacket toUpdatePacket(){return BlockEntityUpdateS2CPacket.create(this);}
}
