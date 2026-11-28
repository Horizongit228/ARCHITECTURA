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
    private long[] glass=new long[64];
    private UniversalGeometry.Spec spec;
    private int glassColor;
    private String frameId="";
    private boolean painted,paid;
    private List<GridGeometry.Face> glassFaces=List.of();
    private List<SmoothGeometry.Face> smoothFaces=List.of();
    private long smoothTick=Long.MIN_VALUE;
    private List<UniversalGeometry.Neighbor> smoothNeighbors=List.of();
    public List<SmoothGeometry.Face> smoothFaces(){
        if(!isFrame()||spec==null||world==null)return smoothFaces;
        if(smoothTick!=world.getTime()){
            smoothTick=world.getTime();var neighbors=UniversalLinks.neighbors(world,pos);
            if(!neighbors.equals(smoothNeighbors)){
                smoothNeighbors=neighbors;smoothFaces=SmoothGeometry.mesh(spec,new UniversalGeometry.Mesh(grid,glass),neighbors);
            }
        }
        return smoothFaces;
    }
    private Identifier material=Identifier.ofVanilla("stone");
    private VoxelShape shape=VoxelShapes.fullCube();
    private List<GridGeometry.Face> faces=GridGeometry.faces(grid);
    public ConstructorEntity(BlockPos pos,BlockState state){super(Architectura.CONSTRUCTOR_TYPE,pos,state);}
    public long[] grid(){long[] a=grid.clone();for(int i=0;i<a.length;i++)a[i]|=glass[i];return a;}
    public Identifier material(){return material;}
    public boolean isFrame(){return !frameId.isEmpty()&&Architectura.FRAMES.containsKey(frameId);}
    public String frameId(){return frameId;}
    public boolean painted(){return painted;}
    public void setFrame(String id){if(Architectura.FRAMES.containsKey(id))frameId=id;}
    public void paint(Identifier id,boolean consumed){material=id;painted=true;paid=consumed;sync();}
    public net.minecraft.item.ItemStack materialRefund(){return paid?new net.minecraft.item.ItemStack(materialBlock()):net.minecraft.item.ItemStack.EMPTY;}
    public net.minecraft.item.ItemStack removePaint(){var refund=materialRefund();painted=false;paid=false;material=Identifier.ofVanilla("oak_planks");sync();return refund;}
    public UniversalGeometry.Spec spec(){return spec;}
    public int glassColor(){return glassColor;}
    public List<GridGeometry.Face> glassFaces(){return glassFaces;}
    public boolean glassAt(int x,int y,int z){return GridGeometry.get(glass,x,y,z);}
    public boolean solidAt(int x,int y,int z){return GridGeometry.get(grid,x,y,z);}
    public boolean sameMesh(UniversalGeometry.Mesh mesh){return java.util.Arrays.equals(grid,mesh.solid())&&java.util.Arrays.equals(glass,mesh.glass());}
    public void applyLinkedMesh(UniversalGeometry.Mesh mesh){
        if(sameMesh(mesh))return;grid=mesh.solid().clone();glass=mesh.glass().clone();rebuild();sync();
    }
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
    private void rebuild(){smoothTick=Long.MIN_VALUE;smoothNeighbors=List.of();shape=collision(grid());faces=GridGeometry.faces(grid);glassFaces=GridGeometry.faces(glass);smoothFaces=isFrame()?SmoothGeometry.mesh(spec,new UniversalGeometry.Mesh(grid,glass)):List.of();}
    private void sync(){
        markDirty();
        if(world instanceof ServerWorld server){
            server.getChunkManager().markForUpdate(pos);
            server.updateNeighbors(pos,getCachedState().getBlock());
        }
    }
    public void edit(long[] next,Identifier texture){
        if(!GridGeometry.valid(next))return;
        spec=null;grid=next.clone();glass=new long[64];material=texture;rebuild();sync();
        if(world!=null)UniversalLinks.schedule(world,pos);
    }
    public void preset(UniversalGeometry.Spec next,Identifier texture,int color,UniversalGeometry.Mesh mesh){
        spec=next;material=texture;glassColor=Math.max(0,Math.min(4,color));
        grid=mesh.solid().clone();glass=mesh.glass().clone();rebuild();sync();
        if(world!=null)UniversalLinks.schedule(world,pos);
    }
    public void refreshLinks(){
        if(spec==null||!(world instanceof ServerWorld server))return;
        var mesh=UniversalGeometry.build(spec,UniversalLinks.neighbors(world,pos));
        if(sameMesh(mesh))return;
        long[] delta=mesh.all(),old=grid();for(int i=0;i<delta.length;i++)delta[i]&=~old[i];
        if(GridGeometry.valid(delta)&&!server.doesNotIntersectEntities(null,collision(delta).offset(pos.getX(),pos.getY(),pos.getZ()))){
            server.scheduleBlockTick(pos,Architectura.CONSTRUCTOR,20);return;
        }
        applyLinkedMesh(mesh);
    }
    @Override protected void writeNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.writeNbt(nbt,lookup);nbt.putLongArray("Grid",grid);nbt.putString("Material",material.toString());
        if(isFrame()){nbt.putString("FrameId",frameId);nbt.putBoolean("Painted",painted);nbt.putBoolean("PaidMaterial",paid);}
        nbt.putLongArray("Glass",glass);nbt.putInt("GlassColor",glassColor);
        if(spec!=null)nbt.putIntArray("Universal",spec.data());
    }
    @Override protected void readNbt(NbtCompound nbt,RegistryWrapper.WrapperLookup lookup){
        super.readNbt(nbt,lookup);
        long[] a=nbt.getLongArray("Grid"),g=nbt.getLongArray("Glass");
        spec=UniversalGeometry.Spec.read(nbt.getIntArray("Universal"));
        glass=g.length==64?g:new long[64];grid=a.length==64?a:GridGeometry.full();
        if(!GridGeometry.valid(grid())){grid=GridGeometry.full();glass=new long[64];spec=null;}
        frameId=nbt.getString("FrameId");painted=isFrame()&&nbt.getBoolean("Painted");paid=painted&&nbt.getBoolean("PaidMaterial");
        glassColor=Math.max(0,Math.min(4,nbt.getInt("GlassColor")));
        Identifier id=Identifier.tryParse(nbt.getString("Material"));
        material=id!=null&&Registries.BLOCK.containsId(id)?id:Identifier.ofVanilla("stone");rebuild();
    }
    @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup){return createNbt(lookup);}
    @Override public BlockEntityUpdateS2CPacket toUpdatePacket(){return BlockEntityUpdateS2CPacket.create(this);}
}
