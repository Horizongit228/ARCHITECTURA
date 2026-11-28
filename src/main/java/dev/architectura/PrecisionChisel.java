package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Main hand: chisel; offhand: a fixed architectural block. Shift selects quarter size. */
public final class PrecisionChisel extends Item {
    private final boolean fine;
    public PrecisionChisel() { this(false); }
    public PrecisionChisel(boolean fine) { super(new Settings().maxCount(1)); this.fine=fine; }
    static ActionResult notice(ItemUsageContext c,String key) {
        if(!c.getWorld().isClient && c.getPlayer()!=null)c.getPlayer().sendMessage(Text.translatable("message.architectura."+key),true);
        return ActionResult.SUCCESS;
    }
    private static int snap(double v,int size) { return Math.max(0,Math.min(16-size,(int)Math.floor(v*16/size)*size)); }
    static Vec3d local(Vec3d hit,BlockPos p) { return hit.subtract(p.getX(),p.getY(),p.getZ()); }
    static Vec3d nudge(Vec3d hit,Direction d,double epsilon) { return hit.add(d.getOffsetX()*epsilon,d.getOffsetY()*epsilon,d.getOffsetZ()*epsilon); }
    @Override public ActionResult useOnBlock(ItemUsageContext c) {
        var player=c.getPlayer();World world=c.getWorld();
        if(player==null || c.getHand()!=Hand.MAIN_HAND) return ActionResult.PASS;
        var input=player.getOffHandStack();
        if(!(input.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ArchitecturalBlock block) || block instanceof ConnectedWallBlock)
            return notice(c,"part_material");
        BlockPos clicked=c.getBlockPos();
        Direction side=c.getSide();
        Vec3d hit=nudge(c.getHitPos(),side,.0001);
        BlockPos pos=BlockPos.ofFloored(hit);
        // Only modify the clicked cell or its immediate face neighbor.
        if(!pos.equals(clicked) && !pos.equals(clicked.offset(side))) pos=clicked.offset(side);
        if(!world.getBlockState(pos).isOf(Architectura.CELL) && !world.getBlockState(pos).isAir()) {
            pos=clicked.offset(side);
        }
        if(!player.canModifyAt(world,pos) || !player.canModifyAt(world,clicked))return ActionResult.FAIL;
        boolean existing=world.getBlockState(pos).isOf(Architectura.CELL);
        if(!existing && !world.getBlockState(pos).isAir())return notice(c,"part_occupied");
        int size=fine?(player.isSneaking()?1:2):(player.isSneaking()?4:8);
        var local=local(hit,pos);
        Direction facing=block.placementFacing(world,pos,side,player.getHorizontalFacing().getOpposite(),false);
        if(world.getBlockEntity(clicked) instanceof MultipartEntity neighbor) {
            var previous=neighbor.at(local(nudge(c.getHitPos(),side,-.0001),clicked));
            if(previous!=null && block.acceptsContinuation(previous.block()))facing=previous.facing();
        }
        String id=Registries.BLOCK.getId(block).getPath();
        var part=new MultipartPart(id,snap(local.x,size),snap(local.y,size),snap(local.z,size),size,facing);
        if(!part.valid())return ActionResult.FAIL;
        if(existing && (!(world.getBlockEntity(pos) instanceof MultipartEntity e) || !e.canAdd(part)))return notice(c,"part_occupied");
        if(!world.doesNotIntersectEntities(null,part.shape().offset(pos.getX(),pos.getY(),pos.getZ())))return notice(c,"part_occupied");
        if(world.isClient)return ActionResult.SUCCESS;
        if(!existing && !world.setBlockState(pos,Architectura.CELL.getDefaultState(),Block.NOTIFY_ALL))return ActionResult.FAIL;
        if(!(world.getBlockEntity(pos) instanceof MultipartEntity e) || !e.add(part)) {
            if(!existing)world.removeBlock(pos,false);
            return ActionResult.FAIL;
        }
        if(!player.isCreative())input.decrement(1);
        return ActionResult.SUCCESS;
    }
}
