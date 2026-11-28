package dev.architectura;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;

public final class ConstructorBlock extends Block implements BlockEntityProvider {
    public ConstructorBlock(Settings settings){super(settings);}
    @Override public BlockEntity createBlockEntity(BlockPos p,BlockState s){return new ConstructorEntity(p,s);}
    @Override protected BlockRenderType getRenderType(BlockState state){return BlockRenderType.INVISIBLE;}
    private VoxelShape geometry(BlockView world,BlockPos pos){return world.getBlockEntity(pos) instanceof ConstructorEntity e?e.shape():VoxelShapes.fullCube();}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCullingShape(BlockState state,BlockView world,BlockPos pos){return VoxelShapes.empty();}
    @Override protected void onBlockAdded(BlockState state,World world,BlockPos pos,BlockState oldState,boolean notify){
        super.onBlockAdded(state,world,pos,oldState,notify);
        if(!oldState.isOf(this))UniversalLinks.schedule(world,pos);
    }
    @Override protected void onStateReplaced(BlockState state,World world,BlockPos pos,BlockState next,boolean moved){
        super.onStateReplaced(state,world,pos,next,moved);
        if(!next.isOf(this))UniversalLinks.schedule(world,pos);
    }
    @Override protected BlockState getStateForNeighborUpdate(BlockState state,net.minecraft.util.math.Direction direction,BlockState neighbor,net.minecraft.world.WorldAccess world,BlockPos pos,BlockPos neighborPos){
        if(!world.isClient())world.scheduleBlockTick(pos,this,1);
        return super.getStateForNeighborUpdate(state,direction,neighbor,world,pos,neighborPos);
    }
    @Override protected void scheduledTick(BlockState state,ServerWorld world,BlockPos pos,Random random){
        if(world.getBlockEntity(pos) instanceof ConstructorEntity cell)cell.refreshLinks();
    }
    @Override public net.minecraft.item.ItemStack getPickStack(net.minecraft.world.WorldView world,BlockPos pos,BlockState state){
        return world.getBlockEntity(pos) instanceof ConstructorEntity e&&e.isFrame()?new net.minecraft.item.ItemStack(Architectura.FRAMES.get(e.frameId())):net.minecraft.item.ItemStack.EMPTY;
    }
    @Override protected java.util.List<net.minecraft.item.ItemStack> getDroppedStacks(BlockState state,net.minecraft.loot.context.LootContextParameterSet.Builder builder){
        if(!(builder.getOptional(net.minecraft.loot.context.LootContextParameters.BLOCK_ENTITY) instanceof ConstructorEntity e)||!e.isFrame())return java.util.List.of();
        var out=new java.util.ArrayList<net.minecraft.item.ItemStack>();
        out.add(new net.minecraft.item.ItemStack(Architectura.FRAMES.get(e.frameId())));
        var refund=e.materialRefund();if(!refund.isEmpty())out.add(refund);
        return out;
    }
    @Override protected int getOpacity(BlockState state,BlockView world,BlockPos pos){return 0;}
}
