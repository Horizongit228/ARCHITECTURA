package dev.architectura;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Bounded server-side Creative clipboard. Only universal constructor cells
 * are captured; no inventory contents, entities or arbitrary NBT. */
public final class Blueprints {
    private Blueprints(){}
    private record Selection(ServerWorld world,BlockPos start){}
    private record Part(BlockPos offset,long[] grid,UniversalGeometry.Spec spec,Identifier material,int color){}
    private static final Map<ServerPlayerEntity,Selection> SELECT=new WeakHashMap<>();
    private static final Map<ServerPlayerEntity,List<Part>> CLIPBOARD=new WeakHashMap<>();
    public record Command(BlockPos target,boolean paste) implements CustomPayload {
        public static final Id<Command> ID=new Id<>(Architectura.id("blueprint_command"));
        public static final PacketCodec<RegistryByteBuf,Command> CODEC=PacketCodec.of(Command::write,Command::read);
        private void write(RegistryByteBuf b){b.writeBlockPos(target);b.writeBoolean(paste);}
        private static Command read(RegistryByteBuf b){return new Command(b.readBlockPos(),b.readBoolean());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    private static void message(ServerPlayerEntity p,String key,Object... values){
        p.sendMessage(Text.translatable("message.architectura.blueprint_"+key,values),true);
    }
    public static void init(){
        PayloadTypeRegistry.playC2S().register(Command.ID,Command.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Command.ID,(packet,context)->{
            var p=context.player();var world=p.getServerWorld();
            if(!p.isCreative()||p.isSpectator())return;
            var ray=p.raycast(p.getBlockInteractionRange(),1f,false);
            if(!(ray instanceof BlockHitResult hit)||ray.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(packet.target()))return;
            if(packet.paste())paste(p,world,hit.getBlockPos().offset(hit.getSide()));
            else capture(p,world,hit.getBlockPos());
        });
    }
    private static void capture(ServerPlayerEntity p,ServerWorld world,BlockPos pos){
        var first=SELECT.remove(p);
        if(first==null||first.world()!=world){SELECT.put(p,new Selection(world,pos.toImmutable()));message(p,"first");return;}
        var a=first.start();int x=Math.min(a.getX(),pos.getX()),y=Math.min(a.getY(),pos.getY()),z=Math.min(a.getZ(),pos.getZ());
        int X=Math.max(a.getX(),pos.getX()),Y=Math.max(a.getY(),pos.getY()),Z=Math.max(a.getZ(),pos.getZ());
        if(X-x>=8||Y-y>=8||Z-z>=8){message(p,"large");return;}
        List<Part> parts=new ArrayList<>();
        for(int j=y;j<=Y;j++)for(int k=z;k<=Z;k++)for(int i=x;i<=X;i++){
            var q=new BlockPos(i,j,k);
            if(!world.isChunkLoaded(q)||!p.canModifyAt(world,q)){message(p,"blocked");return;}
            if(world.getBlockEntity(q) instanceof ConstructorEntity e){
                if(parts.size()>=64){message(p,"large");return;}
                parts.add(new Part(new BlockPos(i-x,j-y,k-z),e.grid(),e.spec(),e.material(),e.glassColor()));
            }
        }
        if(parts.isEmpty()){message(p,"empty");return;}
        CLIPBOARD.put(p,List.copyOf(parts));message(p,"copied",parts.size());
    }
    private static void paste(ServerPlayerEntity p,ServerWorld world,BlockPos origin){
        var parts=CLIPBOARD.get(p);
        if(parts==null||parts.isEmpty()){message(p,"empty");return;}
        List<BlockPos> targets=new ArrayList<>();List<BlockState> before=new ArrayList<>();
        for(var part:parts){
            var q=origin.add(part.offset());
            if(!world.isChunkLoaded(q)||world.isOutOfHeightLimit(q)||!world.getWorldBorder().contains(q)
                ||!p.canModifyAt(world,q)||!world.getBlockState(q).isAir()
                ||!world.doesNotIntersectEntities(null,VoxelShapes.fullCube().offset(q.getX(),q.getY(),q.getZ()))){
                message(p,"blocked");return;
            }
            targets.add(q);before.add(world.getBlockState(q));
        }
        int placed=0;
        for(int i=0;i<parts.size();i++){
            var q=targets.get(i);var part=parts.get(i);
            if(!world.setBlockState(q,Architectura.CONSTRUCTOR.getDefaultState(),Block.NOTIFY_ALL))break;
            placed++;
            if(!(world.getBlockEntity(q) instanceof ConstructorEntity cell))break;
            if(part.spec()==null)cell.edit(part.grid(),part.material());
            else cell.preset(part.spec(),part.material(),part.color(),UniversalGeometry.base(part.spec()));
        }
        boolean complete=placed==parts.size();
        if(complete)for(var q:targets)if(!(world.getBlockEntity(q) instanceof ConstructorEntity)){complete=false;break;}
        if(!complete){
            for(int i=placed-1;i>=0;i--)world.setBlockState(targets.get(i),before.get(i),Block.NOTIFY_ALL);
            message(p,"blocked");return;
        }
        for(var q:targets)UniversalLinks.schedule(world,q);
        message(p,"pasted",placed);
    }
}
