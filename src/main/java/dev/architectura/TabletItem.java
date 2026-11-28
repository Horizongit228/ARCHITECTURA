package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import java.util.List;

public final class TabletItem extends Item {
    public TabletItem(Settings settings){super(settings);}
    public record Plan(BlockPos pos,TabletDesign.Design design,UniversalGeometry.Mesh mesh,VoxelShape shape,boolean allowed){}
    public static Plan plan(World world,PlayerEntity player,ItemStack stack,BlockHitResult hit){
        var pos=hit.getBlockPos().offset(hit.getSide());
        var design=TabletDesign.read(stack);
        var mesh=UniversalGeometry.build(design.spec(),UniversalLinks.neighbors(world,pos));
        var shape=ConstructorEntity.collision(mesh.all());
        boolean allowed=player.isCreative()&&!player.isSpectator()&&world.isChunkLoaded(pos)&&!world.isOutOfHeightLimit(pos)
            &&world.getWorldBorder().contains(pos)&&player.canModifyAt(world,pos)&&world.getBlockState(pos).isAir()
            &&world.doesNotIntersectEntities(null,shape.offset(pos.getX(),pos.getY(),pos.getZ()));
        return new Plan(pos,design,mesh,shape,allowed);
    }
    @Override public ActionResult useOnBlock(ItemUsageContext context){
        var player=context.getPlayer();var world=context.getWorld();
        if(player==null||!player.isCreative()||context.getHand()!=Hand.MAIN_HAND)return ActionResult.PASS;
        if(player.isSneaking())return ActionResult.SUCCESS;
        var plan=plan(world,player,context.getStack(),new BlockHitResult(context.getHitPos(),context.getSide(),context.getBlockPos(),false));
        if(!plan.allowed())return ActionResult.FAIL;
        if(world.isClient)return ActionResult.SUCCESS;
        var pos=plan.pos();var before=world.getBlockState(pos);
        if(!world.setBlockState(pos,Architectura.CONSTRUCTOR.getDefaultState(),Block.NOTIFY_ALL))return ActionResult.FAIL;
        if(!(world.getBlockEntity(pos) instanceof ConstructorEntity e)){world.setBlockState(pos,before,Block.NOTIFY_ALL);return ActionResult.FAIL;}
        e.preset(plan.design().spec(),plan.design().material(),plan.design().glass(),plan.mesh());
        return ActionResult.SUCCESS;
    }
    @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand){
        return TypedActionResult.pass(player.getStackInHand(hand));
    }
}
