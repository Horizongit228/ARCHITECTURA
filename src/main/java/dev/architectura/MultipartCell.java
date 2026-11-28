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

public final class MultipartCell extends Block implements BlockEntityProvider {
    public MultipartCell(Settings settings) { super(settings); }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new MultipartEntity(pos,state); }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }
    private VoxelShape geometry(BlockView world,BlockPos pos) {
        return world.getBlockEntity(pos) instanceof MultipartEntity e ? e.shape() : VoxelShapes.empty();
    }
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context) { return geometry(world,pos); }
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context) { return geometry(world,pos); }
    @Override protected void onStateReplaced(BlockState state,World world,BlockPos pos,BlockState next,boolean moved) {
        if(!state.isOf(next.getBlock()) && !world.isClient && world.getBlockEntity(pos) instanceof MultipartEntity e) {
            for(var p:e.parts()) Block.dropStack(world,pos,p.stack());
        }
        super.onStateReplaced(state,world,pos,next,moved);
    }
}
