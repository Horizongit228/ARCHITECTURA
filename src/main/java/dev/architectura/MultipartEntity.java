package dev.architectura;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import java.util.ArrayList;
import java.util.List;

public final class MultipartEntity extends BlockEntity {
    public static final int LIMIT=24;
    private final List<MultipartPart> parts=new ArrayList<>();
    private VoxelShape shape=VoxelShapes.empty();
    public MultipartEntity(BlockPos pos, BlockState state) { super(Architectura.CELL_TYPE,pos,state); }
    public List<MultipartPart> parts() { return List.copyOf(parts); }
    public VoxelShape shape() { return shape; }
    public boolean canAdd(MultipartPart part) {
        return part.valid() && parts.size()<LIMIT && parts.stream().noneMatch(part::overlaps);
    }
    public boolean add(MultipartPart part) { if(!canAdd(part))return false;parts.add(part);changed();return true; }
    public MultipartPart at(Vec3d local) {
        for(var part:parts)for(var box:part.shape().getBoundingBoxes())
            if(local.x>=box.minX-.00001&&local.x<=box.maxX+.00001&&local.y>=box.minY-.00001&&local.y<=box.maxY+.00001
                &&local.z>=box.minZ-.00001&&local.z<=box.maxZ+.00001)return part;
        return parts.stream().filter(p->p.contains(local)).findFirst().orElse(null);
    }
    public boolean replace(MultipartPart old, MultipartPart next) {
        int i=parts.indexOf(old);
        if(i<0 || !next.valid() || parts.stream().anyMatch(p->p!=old && p.overlaps(next))) return false;
        parts.set(i,next);changed();return true;
    }
    public boolean remove(MultipartPart part) { if(!parts.remove(part))return false;changed();return true; }
    private void rebuild() {
        VoxelShape s=VoxelShapes.empty();
        for(var part:parts)s=VoxelShapes.union(s,part.shape());
        shape=s;
    }
    private void changed() {
        rebuild();markDirty();
        if(world instanceof ServerWorld server)server.getChunkManager().markForUpdate(pos);
    }
    @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt,lookup);
        NbtList list=new NbtList();
        for(var p:parts)list.add(p.write());
        nbt.put("Parts",list);
    }
    @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt,lookup);parts.clear();
        NbtList list=nbt.getList("Parts",NbtElement.COMPOUND_TYPE);
        for(int i=0;i<list.size() && parts.size()<LIMIT;i++) {
            var p=MultipartPart.read(list.getCompound(i));
            if(p!=null && canAdd(p))parts.add(p);
        }
        rebuild();
    }
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup) { return createNbt(lookup); }
    @Override public BlockEntityUpdateS2CPacket toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
}
