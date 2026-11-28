package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.math.BlockPos;

/** Identical placement context for client preview and actual vanilla placement. */
public final class ArchitecturalBlockItem extends BlockItem {
    public ArchitecturalBlockItem(Block block,Settings settings){super(block,settings);}
    @Override public ItemPlacementContext getPlacementContext(ItemPlacementContext context){
        if(!(getBlock() instanceof SpatialJoinBlock target)||!target.diagonalFamily()
            ||context.getPlayer()==null||context.getPlayer().isSneaking()
            ||!context.getSide().getAxis().isHorizontal()||BuildingControls.choice(context.getPlayer()).alignment()!=0||BuildingControls.choice(context.getPlayer()).facing()!=-1)return context;
        var world=context.getWorld();
        BlockPos clicked=context.getBlockPos().offset(context.getSide().getOpposite());
        var old=world.getBlockState(clicked);
        if(!(old.getBlock() instanceof SpatialJoinBlock source)||!source.straightDiagonal(old)||!target.acceptsContinuation(source))return context;
        var hit=context.getHitPos();
        var end=DiagonalLinks.endpoint(source.negativeDiagonal(old),hit.x-clicked.getX(),hit.z-clicked.getZ(),
            context.getSide().getOffsetX(),context.getSide().getOffsetZ());
        if(end==null)return context;
        BlockPos next=clicked.add(end[0],0,end[1]);
        if(!world.isChunkLoaded(next)||!world.getBlockState(next).isAir()
            ||!context.getPlayer().canModifyAt(world,next))return context;
        var snapped=ItemPlacementContext.offset(context,next,context.getSide());
        return snapped.canPlace()?snapped:context;
    }
    public record Plan(BlockPos pos,BlockState state,PositionedEntity.Geometry geometry,int alignment,boolean allowed){}
    public Plan plan(ItemPlacementContext context){
        var block=(ArchitecturalBlock)getBlock();
        var world=context.getWorld();var pos=context.getBlockPos();var player=context.getPlayer();
        var choice=BuildingControls.choice(player);
        var state=block.getPlacementState(context);
        if(state==null)return null;
        if(choice.facing()>=0)state=BuildingControls.refresh(state.with(ArchitecturalBlock.FACING,BuildingControls.direction(choice.facing())),world,pos);
        var normal=state;
        var shape=normal.getOutlineShape(world,pos,ShapeContext.absent());
        var geometry=new PositionedEntity.Geometry(0,0,shape);
        if(choice.alignment()!=0){
            var isolated=block.getDefaultState().with(ArchitecturalBlock.FACING,choice.facing()>=0?BuildingControls.direction(choice.facing()):state.get(ArchitecturalBlock.FACING));
            var moved=PositionedEntity.geometry(isolated,choice.alignment(),world,pos);
            if(moved.shifted()){state=isolated;geometry=moved;}
        }
        boolean allowed=context.canPlace()&&!world.isOutOfHeightLimit(pos)&&world.getWorldBorder().contains(pos)
            &&(player==null||player.canModifyAt(world,pos))&&state.canPlaceAt(world,pos)
            &&(geometry.shifted()?world.doesNotIntersectEntities(null,geometry.shape().offset(pos.getX(),pos.getY(),pos.getZ()))
                :world.canPlace(state,pos,player==null?ShapeContext.absent():ShapeContext.of(player)));
        return new Plan(pos,state,geometry,choice.alignment(),allowed);
    }
    @Override protected BlockState getPlacementState(ItemPlacementContext context){
        var p=plan(context);return p!=null&&p.allowed()?p.state():null;
    }
    @Override protected boolean place(ItemPlacementContext context,BlockState state){
        var plan=plan(context);
        if(plan==null||!plan.allowed())return false;
        if(!plan.geometry().shifted())return super.place(context,state);
        var world=context.getWorld();var pos=plan.pos();var old=world.getBlockState(pos);
        if(!world.setBlockState(pos,Architectura.POSITIONED.getDefaultState(),Block.NOTIFY_ALL))return false;
        if(!(world.getBlockEntity(pos) instanceof PositionedEntity e)){world.setBlockState(pos,old,Block.NOTIFY_ALL);return false;}
        e.set(plan.state(),plan.alignment());
        return true;
    }
}
