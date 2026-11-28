package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

/** A part occupies a reserved grid cube, with actual shape collision inside that cube. */
public record MultipartPart(String id, int x, int y, int z, int size, Direction facing) {
    public ArchitecturalBlock block() { return Architectura.BLOCKS.get(id); }
    public boolean valid() {
        return block()!=null && (size==1 || size==2 || size==4 || size==8 || size==16)
            && x>=0 && y>=0 && z>=0 && x+size<=16 && y+size<=16 && z+size<=16
            && facing.getAxis().isHorizontal();
    }
    public boolean overlaps(MultipartPart p) {
        return x<p.x+p.size && x+size>p.x && y<p.y+p.size && y+size>p.y && z<p.z+p.size && z+size>p.z;
    }
    public BlockState state() { return block().getDefaultState().with(ArchitecturalBlock.FACING,facing); }
    public ItemStack stack() { return new ItemStack(block()); }
    public VoxelShape shape() {
        VoxelShape result=VoxelShapes.empty();
        double s=size/16.0;
        for(var b:block().localShape(facing).getBoundingBoxes()) {
            result=VoxelShapes.union(result,VoxelShapes.cuboid(x/16.0+b.minX*s,y/16.0+b.minY*s,z/16.0+b.minZ*s,
                    x/16.0+b.maxX*s,y/16.0+b.maxY*s,z/16.0+b.maxZ*s));
        }
        return result;
    }
    public boolean contains(Vec3d v) {
        return v.x*16>=x-0.002 && v.x*16<=x+size+0.002 && v.y*16>=y-0.002 && v.y*16<=y+size+0.002 && v.z*16>=z-0.002 && v.z*16<=z+size+0.002;
    }
    public MultipartPart shifted(Direction direction) {
        return new MultipartPart(id,x+direction.getOffsetX(),y+direction.getOffsetY(),z+direction.getOffsetZ(),size,facing);
    }
    public MultipartPart resized(boolean smaller) {
        int next=smaller?Math.max(1,size/2):Math.min(16,size*2);
        return new MultipartPart(id,Math.min(x,16-next),Math.min(y,16-next),Math.min(z,16-next),next,facing);
    }
    public MultipartPart turned(boolean reverse) {
        return new MultipartPart(id,x,y,z,size,reverse?facing.rotateYCounterclockwise():facing.rotateYClockwise());
    }
    public NbtCompound write() {
        var n=new NbtCompound(); n.putString("Id",id); n.putInt("X",x); n.putInt("Y",y); n.putInt("Z",z); n.putInt("Size",size); n.putString("Facing",facing.asString()); return n;
    }
    public static MultipartPart read(NbtCompound n) {
        Direction d=Direction.byName(n.getString("Facing"));
        if(d==null) return null;
        var p=new MultipartPart(n.getString("Id"),n.getInt("X"),n.getInt("Y"),n.getInt("Z"),n.getInt("Size"),d);
        return p.valid()?p:null;
    }
}
