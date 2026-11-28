package dev.architectura;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.text.Text;

/** Server-authoritative manipulation of a single part, with no material creation. */
public final class TransformTool extends Item {
    private final boolean resize;
    public TransformTool(boolean resize) {
        super(new Settings().maxCount(1));
        this.resize=resize;
    }
    @Override public ActionResult useOnBlock(ItemUsageContext context) {
        var world=context.getWorld();
        var pos=context.getBlockPos();
        var player=context.getPlayer();
        if(player==null||context.getHand()!=Hand.MAIN_HAND) return ActionResult.PASS;
        if(!(world.getBlockEntity(pos) instanceof MultipartEntity cell)) {
            if(resize && player.isSneaking())return PartEditing.convert(context,8);
            return PrecisionChisel.notice(context,"edit_first");
        }
        if(!player.canModifyAt(world,pos))return ActionResult.FAIL;
        var hit=PrecisionChisel.nudge(context.getHitPos(),context.getSide(),-.00001);
        var part=cell.at(PrecisionChisel.local(hit,pos));
        if(part==null)return PrecisionChisel.notice(context,"edit_first");
        boolean reverse=player.isSneaking();
        var next=resize?part.resized(reverse):part.shifted(reverse?context.getSide().getOpposite():context.getSide());
        if(next.equals(part))return PrecisionChisel.notice(context,"part_size_limit");
        if(!next.valid())return PrecisionChisel.notice(context,"part_occupied");
        if(!world.isClient) {
            if(!world.doesNotIntersectEntities(null,next.shape().offset(pos.getX(),pos.getY(),pos.getZ()))||!cell.replace(part,next))
                return PrecisionChisel.notice(context,"part_occupied");
            player.sendMessage(Text.translatable("message.architectura.transform",next.x(),next.y(),next.z(),next.size()),true);
        }
        return ActionResult.SUCCESS;
    }
}
