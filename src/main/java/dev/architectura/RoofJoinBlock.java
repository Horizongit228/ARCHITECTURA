package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.StairShape;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import java.util.Map;
import java.util.HashMap;

public final class RoofJoinBlock extends ArchitecturalBlock {
    public static final EnumProperty<StairShape> CORNER=Properties.STAIR_SHAPE;
    private static final Map<String,VoxelShape[][]> CACHE=new HashMap<>();
    private final VoxelShape[][] geometry;
    public RoofJoinBlock(String material,Architectura.Shape definition,Settings settings){
        super(material,definition,settings);
        setDefaultState(getDefaultState().with(CORNER,StairShape.STRAIGHT));
        geometry=CACHE.computeIfAbsent(definition.id(),id->{
            var result=new VoxelShape[4][StairShape.values().length];
            for(int i=0;i<4;i++)for(var corner:StairShape.values())
                result[i][corner.ordinal()]=JoinGeometry.shape(id,corner.asString(),i);
            return result;
        });
    }
    private static int index(Direction d){return switch(d){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder){super.appendProperties(builder);builder.add(CORNER);}
    private boolean compatible(BlockState state){return state.getBlock() instanceof RoofJoinBlock other && shapeId().equals(other.shapeId());}
    private boolean different(BlockState state,BlockView world,BlockPos pos,Direction d){
        var neighbor=world.getBlockState(pos.offset(d));
        return !compatible(neighbor)||neighbor.get(FACING)!=state.get(FACING);
    }
    public BlockState refresh(BlockState state,BlockView world,BlockPos pos){
        Direction d=state.get(FACING);
        BlockState front=world.getBlockState(pos.offset(d));
        if(compatible(front)){
            Direction n=front.get(FACING);
            if(n.getAxis()!=d.getAxis()&&different(state,world,pos,n.getOpposite()))
                return state.with(CORNER,n==d.rotateYCounterclockwise()?StairShape.OUTER_LEFT:StairShape.OUTER_RIGHT);
        }
        BlockState back=world.getBlockState(pos.offset(d.getOpposite()));
        if(compatible(back)){
            Direction n=back.get(FACING);
            if(n.getAxis()!=d.getAxis()&&different(state,world,pos,n))
                return state.with(CORNER,n==d.rotateYCounterclockwise()?StairShape.INNER_LEFT:StairShape.INNER_RIGHT);
        }
        return state.with(CORNER,StairShape.STRAIGHT);
    }
    @Override public BlockState getPlacementState(ItemPlacementContext c){var facing=c.getHorizontalPlayerFacing().getOpposite();
        return refresh(getDefaultState().with(FACING,facing),c.getWorld(),c.getBlockPos());}
    @Override protected BlockState getStateForNeighborUpdate(BlockState state,Direction direction,BlockState neighbor,WorldAccess world,BlockPos pos,BlockPos neighborPos){
        return direction.getAxis().isHorizontal()?refresh(state,world,pos):super.getStateForNeighborUpdate(state,direction,neighbor,world,pos,neighborPos);
    }
    @Override protected void onBlockAdded(BlockState state,World world,BlockPos pos,BlockState oldState,boolean notify){
        super.onBlockAdded(state,world,pos,oldState,notify);
        if(!world.isClient&&!oldState.isOf(this)){var next=refresh(state,world,pos);if(next!=state)world.setBlockState(pos,next,Block.NOTIFY_ALL);}
    }
    @Override public BlockState mirror(BlockState state,BlockMirror mirror){
        var result=state.with(FACING,mirror.apply(state.get(FACING)));
        if(mirror==BlockMirror.NONE)return result;
        return result.with(CORNER,switch(state.get(CORNER)){case INNER_LEFT->StairShape.INNER_RIGHT;case INNER_RIGHT->StairShape.INNER_LEFT;case OUTER_LEFT->StairShape.OUTER_RIGHT;case OUTER_RIGHT->StairShape.OUTER_LEFT;default->StairShape.STRAIGHT;});
    }
    private VoxelShape shape(BlockState state){return geometry[index(state.get(FACING))][state.get(CORNER).ordinal()];}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
}
