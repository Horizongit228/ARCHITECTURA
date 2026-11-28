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

/** Centered, four-way architectural walls. Connection flags are saved and networked as block states. */
public final class ConnectedWallBlock extends ArchitecturalBlock {
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final BooleanProperty[] CONNECTIONS = {Properties.NORTH, Properties.EAST, Properties.SOUTH, Properties.WEST};
    private final VoxelShape[] connectedShapes = new VoxelShape[16];
    private final VoxelShape isolatedNS, isolatedEW;
    private final int height;

    public ConnectedWallBlock(String material, Architectura.Shape definition, Settings settings) {
        super(material, definition, settings);
        BlockState initial = getDefaultState();
        for (BooleanProperty property : CONNECTIONS) initial = initial.with(property, false);
        setDefaultState(initial);
        int a = 8 - definition.connectionWidth()/2, b = 8 + definition.connectionWidth()/2;
        height = definition.connectionHeight();
        isolatedNS = createCuboidShape(a,0,0,b,height,16);
        isolatedEW = createCuboidShape(0,0,a,16,height,b);
        VoxelShape center = createCuboidShape(a,0,a,b,height,b);
        VoxelShape[] arms = {
            createCuboidShape(a,0,0,b,height,a),
            createCuboidShape(b,0,a,16,height,b),
            createCuboidShape(a,0,b,b,height,16),
            createCuboidShape(0,0,a,a,height,b)
        };
        for (int mask=0; mask<16; mask++) {
            VoxelShape result = center;
            for (int i=0; i<4; i++) if ((mask & (1<<i)) != 0) result = VoxelShapes.union(result, arms[i]);
            connectedShapes[mask] = result;
        }
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(CONNECTIONS);
    }
    private static BooleanProperty property(Direction direction) {
        return switch (direction) {
            case NORTH -> Properties.NORTH; case EAST -> Properties.EAST;
            case SOUTH -> Properties.SOUTH; case WEST -> Properties.WEST;
            default -> throw new IllegalArgumentException("Expected horizontal direction");
        };
    }
    private boolean connects(BlockState neighbor, BlockView world, BlockPos neighborPos, Direction direction) {
        return neighbor.getBlock() instanceof ConnectedWallBlock
                || neighbor.isSideSolidFullSquare(world, neighborPos, direction.getOpposite());
    }
    public BlockState refresh(BlockState state, BlockView world, BlockPos pos) {
        for (Direction direction : DIRECTIONS) {
            BlockPos neighborPos = pos.offset(direction);
            state = state.with(property(direction), connects(world.getBlockState(neighborPos),world,neighborPos,direction));
        }
        return state;
    }
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        return refresh(super.getPlacementState(context),context.getWorld(),context.getBlockPos());
    }
    @Override protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction,
            BlockState neighbor, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.with(property(direction),connects(neighbor,world,neighborPos,direction));
        }
        return super.getStateForNeighborUpdate(state,direction,neighbor,world,pos,neighborPos);
    }
    @Override protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        super.onBlockAdded(state,world,pos,oldState,notify);
        if (!world.isClient && !oldState.isOf(this)) {
            BlockState refreshed = refresh(state,world,pos);
            if (refreshed != state) world.setBlockState(pos,refreshed,Block.NOTIFY_ALL);
        }
    }
    @Override public BlockState rotate(BlockState state, BlockRotation rotation) {
        BlockState result = super.rotate(state,rotation);
        for (Direction d : DIRECTIONS) result = result.with(property(rotation.rotate(d)),state.get(property(d)));
        return result;
    }
    @Override public BlockState mirror(BlockState state, BlockMirror mirror) {
        BlockState result = state.with(FACING,mirror.apply(state.get(FACING)));
        for (Direction d : DIRECTIONS) result = result.with(property(mirror.apply(d)),state.get(property(d)));
        return result;
    }
    @Override public VoxelShape localShape(Direction facing) { return facing.getAxis()==Direction.Axis.X ? isolatedNS : isolatedEW; }
    private VoxelShape shape(BlockState state) {
        int mask=0;
        for (int i=0;i<4;i++) if (state.get(CONNECTIONS[i])) mask |= 1<<i;
        if (mask==0) return state.get(FACING).getAxis()==Direction.Axis.X ? isolatedNS : isolatedEW;
        if (mask==1 || mask==4 || mask==5) return isolatedNS;
        if (mask==2 || mask==8 || mask==10) return isolatedEW;
        return connectedShapes[mask];
    }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state);
    }
}
