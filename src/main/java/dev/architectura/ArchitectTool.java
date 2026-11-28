package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class ArchitectTool extends Item {
    private final boolean brush;
    public ArchitectTool(boolean brush) { super(new Settings().maxCount(1)); this.brush=brush; }
    @Override public ActionResult useOnBlock(ItemUsageContext context) {
        World world=context.getWorld();
        BlockPos pos=context.getBlockPos();
        var player=context.getPlayer();
        BlockState old=world.getBlockState(pos);
        if (player==null) return ActionResult.PASS;
        if(world.getBlockEntity(pos) instanceof ConstructorEntity design){
            if(!player.canModifyAt(world,pos)||!player.isCreative())return PrecisionChisel.notice(context,"creative_only");
            long[] grid=design.grid();var material=design.material();
            if(brush){
                if(!(player.getOffHandStack().getItem() instanceof net.minecraft.item.BlockItem item)
                    ||item.getBlock()==Architectura.CONSTRUCTOR||item.getBlock()==Architectura.CELL)
                    return PrecisionChisel.notice(context,"choose_material");
                material=Registries.BLOCK.getId(item.getBlock());
            }else{
                int turns=player.isSneaking()?3:1;
                for(int i=0;i<turns;i++)grid=GridGeometry.rotate(grid);
            }
            if(!world.isClient){
                if(!world.doesNotIntersectEntities(null,ConstructorEntity.collision(grid).offset(pos.getX(),pos.getY(),pos.getZ())))
                    return PrecisionChisel.notice(context,"constructor_blocked");
                design.edit(grid,material);
            }
            return ActionResult.SUCCESS;
        }
        if (world.getBlockEntity(pos) instanceof MultipartEntity cell) {
            if (!player.canModifyAt(world,pos)) return ActionResult.FAIL;
            var part=cell.at(PrecisionChisel.local(PrecisionChisel.nudge(context.getHitPos(),context.getSide(),-.0001),pos));
            if(part==null)return ActionResult.PASS;
            if(brush) {
                if(!player.isCreative())return PrecisionChisel.notice(context,"creative_only");
                String material=Registries.ITEM.getId(player.getOffHandStack().getItem()).getPath();
                var target=Architectura.BLOCKS.get(Architectura.key(material,part.block().shapeId()));
                if(target==null)return PrecisionChisel.notice(context,"choose_material");
                if(!world.isClient)cell.replace(part,new MultipartPart(Architectura.key(material,part.block().shapeId()),part.x(),part.y(),part.z(),part.size(),part.facing()));
            } else if(player.isSneaking()) {
                if(!world.isClient && cell.remove(part)) {
                    if(!player.isCreative())Block.dropStack(world,pos,part.stack());
                    if(cell.parts().isEmpty())world.removeBlock(pos,false);
                }
            } else {
                var next=part.turned(false);
                if(!world.isClient && world.doesNotIntersectEntities(null,next.shape().offset(pos.getX(),pos.getY(),pos.getZ())))cell.replace(part,next);
            }
            return ActionResult.SUCCESS;
        }
        if (!(old.getBlock() instanceof ArchitecturalBlock block)) return ActionResult.PASS;
        if (!player.canModifyAt(world,pos)) return ActionResult.FAIL;
        BlockState next;
        if (brush) {
            if (!player.isCreative()) {
                if (!world.isClient) player.sendMessage(Text.translatable("message.architectura.creative_only"),true);
                return ActionResult.SUCCESS;
            }
            String material=Registries.ITEM.getId(player.getOffHandStack().getItem()).getPath();
            var target=Architectura.BLOCKS.get(Architectura.key(material,block.shapeId()));
            if (target==null) {
                if (!world.isClient) player.sendMessage(Text.translatable("message.architectura.choose_material"),true);
                return ActionResult.SUCCESS;
            }
            next=target.getDefaultState().with(ArchitecturalBlock.FACING, old.get(ArchitecturalBlock.FACING));
            if(old.getBlock() instanceof WindowJoinBlock && target instanceof WindowJoinBlock)next=next.with(WindowJoinBlock.WINDOW,old.get(WindowJoinBlock.WINDOW));
        } else {
            if(block instanceof WindowJoinBlock && player.isSneaking()) {
                next=old.with(WindowJoinBlock.WINDOW,old.get(WindowJoinBlock.WINDOW)==16?0:16);
            } else next=old.rotate(player.isSneaking()?BlockRotation.COUNTERCLOCKWISE_90:BlockRotation.CLOCKWISE_90);
        }
        if (next.getBlock() instanceof ConnectedWallBlock wall) next=wall.refresh(next,world,pos);
        if (next.getBlock() instanceof AdaptiveJoinBlock join) next=join.refresh(next,world,pos);
        if (next.getBlock() instanceof SpatialJoinBlock spatial) next=spatial.refresh(next,world,pos);
        if (next.getBlock() instanceof RoofJoinBlock roof) next=roof.refresh(next,world,pos);
        if (next.getBlock() instanceof WindowJoinBlock window) next=window.refresh(next,world,pos);
        if (!world.isClient && world.canPlace(next,pos,net.minecraft.block.ShapeContext.absent())) {
            world.setBlockState(pos,next,Block.NOTIFY_ALL);
        }
        return ActionResult.SUCCESS;
    }
}
