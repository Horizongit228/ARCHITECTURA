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
    static int snap(double v,int size) { return Math.max(0,Math.min(16-size,(int)Math.floor(v*16/size)*size)); }
    static Vec3d local(Vec3d hit,BlockPos p) { return hit.subtract(p.getX(),p.getY(),p.getZ()); }
    static Vec3d nudge(Vec3d hit,Direction d,double epsilon) { return hit.add(d.getOffsetX()*epsilon,d.getOffsetY()*epsilon,d.getOffsetZ()*epsilon); }
    @Override public ActionResult useOnBlock(ItemUsageContext c) {
        var player=c.getPlayer();World world=c.getWorld();
        if(player==null || c.getHand()!=Hand.MAIN_HAND) return ActionResult.PASS;
        var input=player.getOffHandStack();
        int size=fine?(player.isSneaking()?1:2):(player.isSneaking()?4:8);
        if(input.isEmpty())return PartEditing.convert(c,size);
        if(!(input.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ArchitecturalBlock block) )
            return notice(c,"part_material");
        var plan=plan(c);
        if(plan==null||!plan.allowed())return notice(c,"part_occupied");
        BlockPos pos=plan.pos();var part=plan.part();
        boolean existing=world.getBlockState(pos).isOf(Architectura.CELL);
        if(!part.valid())return ActionResult.FAIL;
        if(world.isClient)return ActionResult.SUCCESS;

        if(!existing && !world.setBlockState(pos,Architectura.CELL.getDefaultState(),Block.NOTIFY_ALL))return ActionResult.FAIL;
        if(!(world.getBlockEntity(pos) instanceof MultipartEntity e) || !e.add(part)) {
            if(!existing)world.removeBlock(pos,false);
            return ActionResult.FAIL;
        }
        if(!player.isCreative())input.decrement(1);
        return ActionResult.SUCCESS;
    }
    public record Plan(BlockPos pos,MultipartPart part,boolean allowed){}
    public Plan plan(ItemUsageContext c){
        var player=c.getPlayer();World world=c.getWorld();
        if(player==null)return null;
        int size=fine?(player.isSneaking()?1:2):(player.isSneaking()?4:8);
        var input=player.getOffHandStack();
        if(input.isEmpty()){
            var p=PartEditing.part(c,size);
            if(p==null)return null;
            var pos=c.getBlockPos();
            return new Plan(pos,p,p.valid()&&player.canModifyAt(world,pos)&&world.doesNotIntersectEntities(null,p.shape().offset(pos.getX(),pos.getY(),pos.getZ())));
        }
        if(!(input.getItem() instanceof BlockItem bi)||!(bi.getBlock() instanceof ArchitecturalBlock block))return null;
        BlockPos clicked=c.getBlockPos();
        Direction side=c.getSide();
        Vec3d hit=nudge(c.getHitPos(),side,.0001);
        // A ray hits the actual geometry, which may be well inside its
        // reserved slot. Place outside the selected slot instead.
        MultipartPart previous=null;
        if(world.getBlockEntity(clicked) instanceof MultipartEntity cell){
            previous=cell.at(local(nudge(c.getHitPos(),side,-.0001),clicked));
            if(previous!=null){
                Vec3d v=local(hit,clicked);
                double x=v.x,y=v.y,z=v.z;
                switch(side){
                    case EAST -> x=(previous.x()+previous.size())/16.0+.0001;
                    case WEST -> x=previous.x()/16.0-.0001;
                    case UP -> y=(previous.y()+previous.size())/16.0+.0001;
                    case DOWN -> y=previous.y()/16.0-.0001;
                    case SOUTH -> z=(previous.z()+previous.size())/16.0+.0001;
                    case NORTH -> z=previous.z()/16.0-.0001;
                }
                hit=new Vec3d(clicked.getX()+x,clicked.getY()+y,clicked.getZ()+z);
            }
        }
        BlockPos pos=BlockPos.ofFloored(hit);
        // Only modify the clicked cell or its immediate face neighbor.
        if(!pos.equals(clicked) && !pos.equals(clicked.offset(side))) pos=clicked.offset(side);
        if(!world.getBlockState(pos).isOf(Architectura.CELL) && !world.getBlockState(pos).isAir()) {
            pos=clicked.offset(side);
        }

        boolean existing=world.getBlockState(pos).isOf(Architectura.CELL);

        var local=local(hit,pos);
        Direction facing=block.placementFacing(world,pos,side,player.getHorizontalFacing().getOpposite(),false);
        if(previous!=null && block.acceptsContinuation(previous.block()))facing=previous.facing();
        String id=Registries.BLOCK.getId(block).getPath();
        int x=snap(local.x,size),y=snap(local.y,size),z=snap(local.z,size);
        if(previous!=null && pos.equals(clicked)){
            switch(side){
                case EAST -> x=previous.x()+previous.size();
                case WEST -> x=previous.x()-size;
                case UP -> y=previous.y()+previous.size();
                case DOWN -> y=previous.y()-size;
                case SOUTH -> z=previous.z()+previous.size();
                case NORTH -> z=previous.z()-size;
            }
        }
        var part=new MultipartPart(id,x,y,z,size,facing);

        boolean allowed=part.valid()&&player.canModifyAt(world,pos)&&player.canModifyAt(world,clicked)
            &&(existing?world.getBlockEntity(pos) instanceof MultipartEntity e&&e.canAdd(part):world.getBlockState(pos).isAir())
            &&world.doesNotIntersectEntities(null,part.shape().offset(pos.getX(),pos.getY(),pos.getZ()));
        return new Plan(pos,part,allowed);
    }
}
