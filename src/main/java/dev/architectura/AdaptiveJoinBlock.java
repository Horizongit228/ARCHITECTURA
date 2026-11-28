package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import java.util.Map;
import java.util.HashMap;

/** Shared cached geometry; block state stores only facing and actual adjacent connections. */
public final class AdaptiveJoinBlock extends ArchitecturalBlock {
    private static final Direction[] DIR={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private static final BooleanProperty[] PROP={Properties.NORTH,Properties.EAST,Properties.SOUTH,Properties.WEST};
    private static final Map<String,VoxelShape[][]> CACHE=new HashMap<>();
    private final VoxelShape[][] geometry;
    public AdaptiveJoinBlock(String material, Architectura.Shape definition, Settings settings) {
        super(material,definition,settings);
        BlockState state=getDefaultState();
        for(var p:PROP)state=state.with(p,false);
        setDefaultState(state);
        geometry=CACHE.computeIfAbsent(definition.id(),id->{
            var result=new VoxelShape[4][16];
            for(int facing=0;facing<4;facing++)for(int mask=0;mask<16;mask++){
                int local=((mask>>>facing)|(mask<<(4-facing)))&15;
                result[facing][mask]=JoinGeometry.shape(id,Integer.toString(local),facing);
            }
            return result;
        });
    }
    private static int index(Direction d){return switch(d){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder){super.appendProperties(builder);builder.add(PROP);}
    private boolean connects(BlockState neighbor){return neighbor.getBlock() instanceof AdaptiveJoinBlock other && shapeId().equals(other.shapeId());}
    private int neighborMask(BlockView world,BlockPos pos){
        int mask=0;for(int i=0;i<4;i++)if(connects(world.getBlockState(pos.offset(DIR[i]))))mask|=1<<i;return mask;
    }
    public BlockState refresh(BlockState state,BlockView world,BlockPos pos){
        int mask=neighborMask(world,pos);
        for(int i=0;i<4;i++)state=state.with(PROP[i],(mask&(1<<i))!=0);
        if(shapeId().equals("bench") && (mask==1||mask==2||mask==4||mask==8||mask==5||mask==10)){
            for(int i=0;i<4;i++)if((mask&(1<<i))!=0){
                int next=neighborMask(world,pos.offset(DIR[i]));
                if(next!=3&&next!=6&&next!=9&&next!=12)continue;
                // The outside back faces away from the perpendicular arm.
                for(int d=0;d<4;d++)if((next&(1<<d))!=0&&DIR[d].getAxis()!=DIR[i].getAxis()){
                    return state.with(FACING,DIR[d].getOpposite());
                }
            }
        }
        return state;
    }
    @Override public BlockState getPlacementState(ItemPlacementContext context){return refresh(super.getPlacementState(context),context.getWorld(),context.getBlockPos());}
    @Override protected BlockState getStateForNeighborUpdate(BlockState state,Direction direction,BlockState neighbor,WorldAccess world,BlockPos pos,BlockPos neighborPos){
        if(direction.getAxis().isHorizontal())return refresh(state,world,pos);
        return super.getStateForNeighborUpdate(state,direction,neighbor,world,pos,neighborPos);
    }
    @Override protected void onBlockAdded(BlockState state,World world,BlockPos pos,BlockState oldState,boolean notify){
        super.onBlockAdded(state,world,pos,oldState,notify);
        if(!world.isClient&&!oldState.isOf(this)){var next=refresh(state,world,pos);if(next!=state)world.setBlockState(pos,next,Block.NOTIFY_ALL);}
    }
    @Override public BlockState rotate(BlockState state,BlockRotation rotation){
        var result=super.rotate(state,rotation);
        for(int i=0;i<4;i++)result=result.with(PROP[index(rotation.rotate(DIR[i]))],state.get(PROP[i]));
        return result;
    }
    @Override public BlockState mirror(BlockState state,BlockMirror mirror){
        var result=state.with(FACING,mirror.apply(state.get(FACING)));
        for(int i=0;i<4;i++)result=result.with(PROP[index(mirror.apply(DIR[i]))],state.get(PROP[i]));
        return result;
    }
    private VoxelShape shape(BlockState state){
        int mask=0;for(int i=0;i<4;i++)if(state.get(PROP[i]))mask|=1<<i;
        return geometry[index(state.get(FACING))][mask];
    }
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
}
