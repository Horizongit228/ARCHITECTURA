package dev.architectura;
import net.minecraft.block.Block;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class FrameItem extends Item {
    public final String frameId;
    private final UniversalGeometry.Spec preset;
    public FrameItem(String id,UniversalGeometry.Spec preset,Settings settings){super(settings);this.frameId=id;this.preset=preset;}
    public UniversalGeometry.Spec spec(PlayerEntity p){
        var c=BuildingControls.choice(p);
        int facing=c.facing()<0?BuildingControls.index(p.getHorizontalFacing()):c.facing();
        int a=Math.floorMod(preset.angle()+2*facing,8);
        int align=c.alignment()==0?preset.align():c.alignment()-1;
        return new UniversalGeometry.Spec(preset.kind(),preset.width(),preset.height(),preset.depth(),a,align,preset.style(),preset.auto());
    }
    public record Plan(BlockPos pos,UniversalGeometry.Spec spec,UniversalPlacement.Plan geometry,boolean allowed){}
    public Plan plan(World world,PlayerEntity player,BlockHitResult hit){
        var pos=hit.getBlockPos().offset(hit.getSide());var spec=spec(player);
        var geometry=UniversalPlacement.calculate(world,pos,spec);
        return new Plan(pos,spec,geometry,!player.isSpectator()&&UniversalPlacement.allowed(world,player,pos,geometry,false));
    }
    @Override public ActionResult useOnBlock(ItemUsageContext context){
        var p=context.getPlayer();var world=context.getWorld();
        if(p==null||context.getHand()!=Hand.MAIN_HAND||p.isSpectator())return ActionResult.PASS;
        var plan=plan(world,p,new BlockHitResult(context.getHitPos(),context.getSide(),context.getBlockPos(),false));
        if(!plan.allowed())return ActionResult.FAIL;
        if(world.isClient)return ActionResult.SUCCESS;
        var pos=plan.pos();var before=world.getBlockState(pos);
        if(!world.setBlockState(pos,Architectura.CONSTRUCTOR.getDefaultState(),Block.NOTIFY_ALL))return ActionResult.FAIL;
        if(!(world.getBlockEntity(pos) instanceof ConstructorEntity e)){world.setBlockState(pos,before,Block.NOTIFY_ALL);return ActionResult.FAIL;}
        e.setFrame(frameId);
        e.preset(plan.spec(),Identifier.ofVanilla("oak_planks"),0,plan.geometry().mesh());
        UniversalPlacement.applyNeighbors(world,plan.geometry());
        if(!p.isCreative())context.getStack().decrement(1);
        return ActionResult.SUCCESS;
    }
}
