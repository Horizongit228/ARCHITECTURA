package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import java.util.EnumMap;

public class ArchitecturalBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    private final String material, shapeId;
    private final EnumMap<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public ArchitecturalBlock(String material, Architectura.Shape definition, Settings settings) {
        super(settings);
        this.material = material;
        this.shapeId = definition.id();
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
        for (Direction direction : Direction.Type.HORIZONTAL) {
            VoxelShape result = VoxelShapes.empty();
            int turns = switch (direction) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
            for (int[] box : definition.boxes()) {
                int x1=box[0], y1=box[1], z1=box[2], x2=box[3], y2=box[4], z2=box[5];
                for (int i=0; i<turns; i++) {
                    int nx1=16-z2, nx2=16-z1;
                    z1=x1; z2=x2; x1=nx1; x2=nx2;
                }
                result=VoxelShapes.union(result, createCuboidShape(x1,y1,z1,x2,y2,z2));
            }
            shapes.put(direction,result);
        }
    }
    // Rotated/non-axis-aligned surfaces must not be treated as opaque
    // full cubes by the light engine or ambient-occlusion sampler.
    private boolean usesPartialLighting() {
        return shapeId.startsWith("diagonal_") || shapeId.startsWith("slope_")
                || this instanceof SpatialJoinBlock || this instanceof RoofJoinBlock;
    }
    @Override protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
        return usesPartialLighting() ? 1.0f : super.getAmbientOcclusionLightLevel(state,world,pos);
    }
    @Override protected int getOpacity(BlockState state, BlockView world, BlockPos pos) {
        return usesPartialLighting() ? 0 : super.getOpacity(state,world,pos);
    }
    @Override protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return usesPartialLighting() || super.isTransparent(state,world,pos);
    }
    @Override protected VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return usesPartialLighting() ? VoxelShapes.empty() : super.getCullingShape(state,world,pos);
    }
    public String material() { return material; }
    public String shapeId() { return shapeId; }
    public VoxelShape localShape(Direction facing) { return shapes.get(facing); }
    public boolean acceptsContinuation(ArchitecturalBlock other) {
        return shapeId.equals(other.shapeId()) || ((shapeId.startsWith("slope_") || shapeId.startsWith("roof_")) && (other.shapeId().startsWith("slope_") || other.shapeId().startsWith("roof_")));
    }
    public boolean faceMounted() { return switch(shapeId) { case "wall_cladding", "pilaster", "skirting", "shutter", "vertical_slab" -> true; default -> false; }; }
    public Direction placementFacing(BlockView world, BlockPos pos, Direction side, Direction fallback, boolean manual) {
        if (manual) return fallback;

        if (side.getAxis().isHorizontal()) {
            BlockState clicked=world.getBlockState(pos.offset(side.getOpposite()));
            if (clicked.getBlock() instanceof ArchitecturalBlock other && acceptsContinuation(other)) return clicked.get(FACING);
        }
        if (shapeId.startsWith("slope_")) {
            for (Direction d : new Direction[]{fallback, fallback.getOpposite(), fallback.rotateYClockwise(), fallback.rotateYCounterclockwise()}) {
                for (int dy : new int[]{-1,1}) {
                    BlockState neighbor=world.getBlockState(pos.offset(d).add(0,dy,0));
                    if(neighbor.getBlock() instanceof ArchitecturalBlock other && shapeId.equals(other.shapeId()) &&
                       neighbor.get(FACING).getAxis()==d.getAxis())return neighbor.get(FACING);
                }
            }
        }
        if (shapeId.startsWith("diagonal_")) {
            for (int dx : new int[]{-1,1}) for (int dz : new int[]{-1,1}) {
                BlockState neighbor=world.getBlockState(pos.add(dx,0,dz));
                if (neighbor.getBlock() instanceof ArchitecturalBlock other && acceptsContinuation(other)) {
                    Direction facing=neighbor.get(FACING);
                    boolean negativeSlope=facing.getAxis()==Direction.Axis.Z;
                    if ((dx!=dz)==negativeSlope) return facing;
                }
            }
        }
        if (faceMounted() && side.getAxis().isHorizontal()) return side.getOpposite();
        for (Direction d : new Direction[]{fallback, fallback.rotateYClockwise(), fallback.getOpposite(), fallback.rotateYCounterclockwise()}) {
            BlockState neighbor=world.getBlockState(pos.offset(d));
            if (neighbor.getBlock() instanceof ArchitecturalBlock other && acceptsContinuation(other)) return neighbor.get(FACING);
        }
        return fallback;
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        Direction fallback=context.getHorizontalPlayerFacing().getOpposite();
        boolean manual=context.getPlayer()!=null && context.getPlayer().isSneaking();
        return getDefaultState().with(FACING, placementFacing(context.getWorld(),context.getBlockPos(),context.getSide(),fallback,manual));
    }
    @Override public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }
    @Override public BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(FACING)));
    }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes.get(state.get(FACING));
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes.get(state.get(FACING));
    }
}
