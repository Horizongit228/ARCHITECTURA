package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.registry.Registries;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class PartEditing {
    private PartEditing() {}
    static MultipartPart part(ItemUsageContext context,int size){
        var pos=context.getBlockPos();var old=context.getWorld().getBlockState(pos);
        if(!(old.getBlock() instanceof ArchitecturalBlock block))return null;
        Vec3d local=PrecisionChisel.local(context.getHitPos(),pos);
        return new MultipartPart(Registries.BLOCK.getId(block).getPath(),PrecisionChisel.snap(local.x,size),PrecisionChisel.snap(local.y,size),PrecisionChisel.snap(local.z,size),size,old.get(ArchitecturalBlock.FACING));
    }
    static ActionResult convert(ItemUsageContext context, int size) {
        var world=context.getWorld();
        var pos=context.getBlockPos();
        var player=context.getPlayer();
        BlockState old=world.getBlockState(pos);
        if(player==null || !(old.getBlock() instanceof ArchitecturalBlock block))return PrecisionChisel.notice(context,"edit_architecture");
        if(!player.canModifyAt(world,pos))return ActionResult.FAIL;
        var part=part(context,size);
        if(!part.valid())return PrecisionChisel.notice(context,"part_material");
        if(world.isClient)return ActionResult.SUCCESS;
        if(!world.doesNotIntersectEntities(null,part.shape().offset(pos.getX(),pos.getY(),pos.getZ())))return PrecisionChisel.notice(context,"part_occupied");
        if(!world.setBlockState(pos,Architectura.CELL.getDefaultState(),Block.NOTIFY_ALL))return ActionResult.FAIL;
        if(!(world.getBlockEntity(pos) instanceof MultipartEntity cell) || !cell.add(part)){
            world.setBlockState(pos,old,Block.NOTIFY_ALL);
            return ActionResult.FAIL;
        }
        player.sendMessage(net.minecraft.text.Text.translatable("message.architectura.transform",part.x(),part.y(),part.z(),part.size()),true);
        return ActionResult.SUCCESS;
    }
}
