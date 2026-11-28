package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.math.BlockPos;

/** Identical placement context for client preview and actual vanilla placement. */
public final class ArchitecturalBlockItem extends BlockItem {
    public ArchitecturalBlockItem(Block block,Settings settings){super(block,settings);}
    @Override public ItemPlacementContext getPlacementContext(ItemPlacementContext context){
        if(!(getBlock() instanceof SpatialJoinBlock target)||!target.diagonalFamily()
            ||context.getPlayer()==null||context.getPlayer().isSneaking()
            ||!context.getSide().getAxis().isHorizontal())return context;
        var world=context.getWorld();
        BlockPos clicked=context.getBlockPos().offset(context.getSide().getOpposite());
        var old=world.getBlockState(clicked);
        if(!(old.getBlock() instanceof SpatialJoinBlock source)||!source.straightDiagonal(old))return context;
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
}
