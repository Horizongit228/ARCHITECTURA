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
        if (!(old.getBlock() instanceof ArchitecturalBlock block) || player==null) return ActionResult.PASS;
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
        } else {
            next=old.rotate(player.isSneaking()?BlockRotation.COUNTERCLOCKWISE_90:BlockRotation.CLOCKWISE_90);
        }
        if (next.getBlock() instanceof ConnectedWallBlock wall) next=wall.refresh(next,world,pos);
        if (!world.isClient && world.canPlace(next,pos,net.minecraft.block.ShapeContext.absent())) {
            world.setBlockState(pos,next,Block.NOTIFY_ALL);
        }
        return ActionResult.SUCCESS;
    }
}
