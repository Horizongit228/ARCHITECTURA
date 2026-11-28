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

public final class ConstructorBlock extends Block implements BlockEntityProvider {
    public ConstructorBlock(Settings settings){super(settings);}
    @Override public BlockEntity createBlockEntity(BlockPos p,BlockState s){return new ConstructorEntity(p,s);}
    @Override protected BlockRenderType getRenderType(BlockState state){return BlockRenderType.INVISIBLE;}
    private VoxelShape geometry(BlockView world,BlockPos pos){return world.getBlockEntity(pos) instanceof ConstructorEntity e?e.shape():VoxelShapes.fullCube();}
    @Override protected VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context){return geometry(world,pos);}
    @Override protected VoxelShape getCullingShape(BlockState state,BlockView world,BlockPos pos){return VoxelShapes.empty();}
    @Override protected int getOpacity(BlockState state,BlockView world,BlockPos pos){return 0;}
}
