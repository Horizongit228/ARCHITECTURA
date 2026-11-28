package dev.architectura;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

public final class FrameMaterials {
    private FrameMaterials(){}
    public static boolean supported(Block b){
        return !(b instanceof BlockEntityProvider)&&!(b instanceof ArchitecturalBlock)&&b.asItem() instanceof BlockItem;
    }
    public static void init(){
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            if(hand!=Hand.MAIN_HAND||player.isSpectator()||!player.canModifyAt(world,hit.getBlockPos()))return ActionResult.PASS;
            if(!(world.getBlockEntity(hit.getBlockPos()) instanceof ConstructorEntity e)||!e.isFrame())return ActionResult.PASS;
            var stack=player.getStackInHand(hand);
            if(stack.isEmpty()&&player.isSneaking()&&e.painted()){
                if(!world.isClient){
                    var refund=e.removePaint();
                    if(!refund.isEmpty()&&!player.getInventory().insertStack(refund))player.dropItem(refund,false);
                }
                return ActionResult.SUCCESS;
            }
            if(!(stack.getItem() instanceof BlockItem item)||player.isSneaking())return ActionResult.PASS;
            var b=item.getBlock();
            if(!supported(b)||!b.getDefaultState().isFullCube(world,hit.getBlockPos()))return ActionResult.PASS;
            if(e.painted()&&!player.isCreative())return ActionResult.PASS;
            if(!world.isClient){
                if(e.painted()){
                    var refund=e.removePaint();
                    if(!refund.isEmpty()&&!player.getInventory().insertStack(refund))player.dropItem(refund,false);
                }
                e.paint(Registries.BLOCK.getId(b),!player.isCreative());
                if(!player.isCreative())stack.decrement(1);
            }
            return ActionResult.SUCCESS;
        });
    }
}
