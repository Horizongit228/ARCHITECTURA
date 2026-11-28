package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import java.util.HashMap;
import java.util.Map;

/** Four coplanar links. Modes 0..15 remove shared borders; 16 keeps original mullions. */
public final class WindowJoinBlock extends ArchitecturalBlock {
    public static final IntProperty WINDOW=IntProperty.of("window",0,16);
    private static final Map<String,VoxelShape[][]> CACHE=new HashMap<>();
    private final VoxelShape[][] geometry;
    private final int defaultMode;
    public WindowJoinBlock(String material, Architectura.Shape definition, Settings settings){
        super(material,definition,settings);
        defaultMode=definition.id().equals("window_frame")?0:16;
        setDefaultState(getDefaultState().with(WINDOW,defaultMode));
        geometry=CACHE.computeIfAbsent(definition.id(),id->{
            var out=new VoxelShape[4][17];
            for(int t=0;t<4;t++)for(int m=0;m<17;m++)out[t][m]=JoinGeometry.shape(id,Integer.toString(m),t);
            return out;
        });
    }
    private static int index(Direction d){return switch(d){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder){super.appendProperties(builder);builder.add(WINDOW);}
    private boolean compatible(BlockState neighbor,Direction facing){
        return neighbor.getBlock() instanceof WindowJoinBlock
            && neighbor.get(FACING).getAxis()==facing.getAxis() && neighbor.get(WINDOW)<16;
    }
    public BlockState refresh(BlockState state,BlockView world,BlockPos pos){
        if(state.get(WINDOW)==16)return state;
        var facing=state.get(FACING);
        Direction[] dirs={facing.rotateYCounterclockwise(),facing.rotateYClockwise(),Direction.DOWN,Direction.UP};
        int mask=0;
        for(int i=0;i<4;i++)if(compatible(world.getBlockState(pos.offset(dirs[i])),facing))mask|=1<<i;
        return state.with(WINDOW,mask);
    }
    @Override public BlockState getPlacementState(ItemPlacementContext context){
        return refresh(super.getPlacementState(context),context.getWorld(),context.getBlockPos());
    }
    @Override protected BlockState getStateForNeighborUpdate(BlockState state,Direction direction,BlockState neighbor,WorldAccess world,BlockPos pos,BlockPos neighborPos){
        return refresh(state,world,pos);
    }
    @Override protected void onBlockAdded(BlockState state,World world,BlockPos pos,BlockState oldState,boolean notify){
        super.onBlockAdded(state,world,pos,oldState,notify);
        if(!world.isClient&&!oldState.isOf(this)){
            var next=refresh(state,world,pos);if(next!=state)world.setBlockState(pos,next,Block.NOTIFY_ALL);
        }
    }
    @Override public BlockState mirror(BlockState state,BlockMirror mirror){
        if(mirror==BlockMirror.NONE)return state;
        int m=state.get(WINDOW);
        var next=state.with(FACING,mirror.apply(state.get(FACING)));
        return m==16?next:next.with(WINDOW,(m&12)|((m&1)<<1)|((m&2)>>1));
    }
    private VoxelShape shape(BlockState state){return geometry[index(state.get(FACING))][state.get(WINDOW)];}
    @Override public VoxelShape localShape(Direction facing){return geometry[index(facing)][defaultMode];}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return shape(state);}
    @Override protected int getOpacity(BlockState state,BlockView world,BlockPos pos){return 0;}
    @Override protected boolean isTransparent(BlockState state,BlockView world,BlockPos pos){return true;}
}
