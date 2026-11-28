package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import java.util.HashMap;
import java.util.Map;

/** Bounded spatial link states; refreshes nearby diagonals and height transitions. */
public final class SpatialJoinBlock extends ArchitecturalBlock {
    public static final IntProperty LINK=IntProperty.of("link",0,46);
    private static final Direction[] DIR={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private static final Map<String,VoxelShape[][]> CACHE=new HashMap<>();
    private final String family;
    private final double width,height;
    private final VoxelShape[][] geometry;
    public SpatialJoinBlock(String material,Architectura.Shape definition,Settings settings){
        super(material,definition,settings);
        family=definition.spatialFamily();
        width=definition.diagonalWidth()/16.0;
        int h=0;for(int[] b:definition.boxes())h=Math.max(h,b[4]);height=h/16.0;
        setDefaultState(getDefaultState().with(LINK,0));
        geometry=CACHE.computeIfAbsent(definition.id(),id->{
            var out=new VoxelShape[4][47];
            for(int t=0;t<4;t++)for(int m=0;m<47;m++)out[t][m]=JoinGeometry.shape(id,Integer.toString(m),t);
            return out;
        });
    }
    private static int index(Direction d){return switch(d){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder){super.appendProperties(builder);builder.add(LINK);}
    public boolean diagonalFamily(){return family.equals("diagonal");}
    public boolean straightDiagonal(BlockState state){
        int mode=state.get(LINK);
        return diagonalFamily()&&(mode==0||mode==34||mode==35);
    }
    public boolean negativeDiagonal(BlockState state){return DiagonalLinks.negative(index(state.get(FACING)),state.get(LINK));}
    public double diagonalWidth(){return width;}
    public double diagonalHeight(){return height;}
    private boolean compatible(BlockState n){return n.getBlock() instanceof SpatialJoinBlock other && family.equals(other.family)
            &&(!diagonalFamily()||(Math.abs(height-other.height)<1e-8&&Math.abs(width-other.width)<1e-8));}
    private boolean directedDiagonal(BlockView world,BlockPos pos,int dx,int dz){
        var neighbor=world.getBlockState(pos.add(dx,0,dz));
        return compatible(neighbor)&&DiagonalLinks.pointsToward(index(neighbor.get(FACING)),dx,dz);
    }
    @Override public boolean acceptsContinuation(ArchitecturalBlock other){
        return other instanceof SpatialJoinBlock s && family.equals(s.family) && (!diagonalFamily()||(height==s.height&&width==s.width)) || super.acceptsContinuation(other);
    }
    private int level(BlockView world,BlockPos p,Direction d){
        BlockPos side=p.offset(d);
        if(compatible(world.getBlockState(side)))return 0;
        if(compatible(world.getBlockState(side.up())))return 1;
        if(compatible(world.getBlockState(side.down())))return -1;
        return 2;
    }
    private boolean diagonal(BlockView world,BlockPos p,int dx,int dz){
        return compatible(world.getBlockState(p.add(dx,0,dz)));
    }
    public BlockState refresh(BlockState state,BlockView world,BlockPos pos){
        int facing=index(state.get(FACING)), mask=0;
        int[] heights=new int[4];
        for(int i=0;i<4;i++){
            int local=(i+facing)&3;
            heights[i]=level(world,pos,DIR[local]);
            if(heights[i]==0)mask|=1<<i;
        }
        // Diagonal wall chains take priority over an incidental cardinal
        // neighbor; only change axis when the diagonal continuation exists.
        boolean neg=diagonal(world,pos,1,-1)||diagonal(world,pos,-1,1);
        boolean positive=diagonal(world,pos,1,1)||diagonal(world,pos,-1,-1);
        int mode=mask;
        if(family.equals("diagonal")){
            // A cardinal neighbour is not a continuation of a 45-degree
            // line. Do not silently flatten the selected diagonal shape.
            int worldMask=0;
            int[][] offsets={{1,-1},{1,1},{-1,1},{-1,-1}};
            for(int i=0;i<4;i++)if(directedDiagonal(world,pos,offsets[i][0],offsets[i][1]))worldMask|=1<<i;
            return state.with(LINK,DiagonalLinks.stableMode(worldMask,facing));
        }
        if(mask==0 && (neg||positive)){
            boolean usePositive=positive&&!neg || positive&&neg&&(facing%2==1);
            if(facing%2==1)usePositive=!usePositive;
            mode=usePositive?35:34;
        }else if(!family.equals("diagonal")){
            int best=-1,score=-1;
            for(int axis=0;axis<2;axis++){
                int a=axis==0?3:0,b=axis==0?1:2;
                int h1=heights[a],h2=heights[b];
                boolean slope=(h1!=2&&h1!=0)||(h2!=2&&h2!=0);
                if(!slope)continue;
                int count=(h1==2?0:1)+(h2==2?0:1);
                int perpendicular=mask & (axis==0?5:10);
                if(perpendicular!=0)continue;
                int value=count*2+(axis==0?1:0);
                if(value>score){
                    score=value;
                    // NS geometry is an EW run rotated clockwise:
                    // local west becomes north, east becomes south.
                    best=(axis==0?16:25)+(h1==2?1:h1+1)*3+(h2==2?1:h2+1);
                }
            }
            if(best>=0)mode=best;
            else if(family.equals("beam")&&(compatible(world.getBlockState(pos.up()))||compatible(world.getBlockState(pos.down()))))mode=mask==0?36:37;
        }
        return state.with(LINK,mode);
    }
    @Override public BlockState getPlacementState(ItemPlacementContext context){
        var state=super.getPlacementState(context);
        if(diagonalFamily()&&context.getPlayer()!=null&&!context.getPlayer().isSneaking()){
            // Copy the actual diagonal axis, including its link state,
            // rather than just its facing value.
            BlockPos p=context.getBlockPos();
            for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1}){
                BlockState n=context.getWorld().getBlockState(p.add(dx,0,dz));
                if(compatible(n)&&n.getBlock() instanceof SpatialJoinBlock other
                    &&DiagonalLinks.pointsToward(index(n.get(FACING)),dx,dz)){
                    state=state.with(FACING,other.negativeDiagonal(n)?Direction.NORTH:Direction.EAST);
                    return refresh(state,context.getWorld(),p);
                }
            }
        }
        return refresh(state,context.getWorld(),context.getBlockPos());
    }
    @Override protected BlockState getStateForNeighborUpdate(BlockState state,Direction direction,BlockState neighbor,WorldAccess world,BlockPos pos,BlockPos neighborPos){
        return refresh(state,world,pos);
    }
    static void scheduleNearby(World world,BlockPos pos){
        if(world.isClient)return;
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            BlockPos p=pos.add(x,y,z);
            if(!world.isChunkLoaded(p))continue;
            if(world.getBlockState(p).getBlock() instanceof SpatialJoinBlock block)world.scheduleBlockTick(p,block,1);
        }
    }
    @Override protected void onBlockAdded(BlockState state,World world,BlockPos pos,BlockState oldState,boolean notify){
        super.onBlockAdded(state,world,pos,oldState,notify);
        if(!world.isClient&&(!oldState.isOf(this)||oldState.get(FACING)!=state.get(FACING)))scheduleNearby(world,pos);
    }
    @Override protected void onStateReplaced(BlockState state,World world,BlockPos pos,BlockState next,boolean moved){
        super.onStateReplaced(state,world,pos,next,moved);
        if(!world.isClient&&!next.isOf(this))scheduleNearby(world,pos);
    }
    @Override protected void scheduledTick(BlockState state,ServerWorld world,BlockPos pos,Random random){
        var next=refresh(state,world,pos);
        if(next!=state)world.setBlockState(pos,next,Block.NOTIFY_ALL);
    }
    @Override public BlockState rotate(BlockState state,BlockRotation rotation){return super.rotate(state,rotation);}
    @Override public BlockState mirror(BlockState state,BlockMirror mirror){
        // Neighbours recalculate link geometry after placement.
        return super.mirror(state,mirror).with(LINK,0);
    }
    private VoxelShape shape(BlockState state){return geometry[index(state.get(FACING))][state.get(LINK)];}
    @Override public VoxelShape localShape(Direction facing){return geometry[index(facing)][0];}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
}
