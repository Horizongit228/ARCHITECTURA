package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;
import java.util.List;

public final class PositionedBlock extends Block implements BlockEntityProvider {
    public PositionedBlock(Settings settings){super(settings);}
    @Override public BlockEntity createBlockEntity(BlockPos p,BlockState s){return new PositionedEntity(p,s);}
    @Override protected BlockRenderType getRenderType(BlockState state){return BlockRenderType.INVISIBLE;}
    private VoxelShape geometry(BlockView world,BlockPos pos){return world.getBlockEntity(pos) instanceof PositionedEntity e?e.geometry().shape():VoxelShapes.fullCube();}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCullingShape(BlockState state,BlockView world,BlockPos pos){return VoxelShapes.empty();}
    @Override protected int getOpacity(BlockState state,BlockView world,BlockPos pos){return 0;}
    @Override public ItemStack getPickStack(WorldView world,BlockPos pos,BlockState state){
        return world.getBlockEntity(pos) instanceof PositionedEntity e&&e.source()!=null?new ItemStack(e.source().getBlock()):ItemStack.EMPTY;
    }
    @Override protected List<ItemStack> getDroppedStacks(BlockState state,LootContextParameterSet.Builder builder){
        return builder.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof PositionedEntity e&&e.source()!=null
            ?e.source().getDroppedStacks(builder):List.of();
    }
}
