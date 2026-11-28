package dev.architectura;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.BlockItem;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class ConstructorNetworking {
    private ConstructorNetworking(){}
    public record Edit(BlockPos pos,long[] grid,boolean paint) implements CustomPayload {
        public static final Id<Edit> ID=new Id<>(Architectura.id("constructor_edit"));
        public static final PacketCodec<RegistryByteBuf,Edit> CODEC=PacketCodec.of(Edit::write,Edit::read);
        private void write(RegistryByteBuf b){b.writeBlockPos(pos);for(int i=0;i<GridGeometry.WORDS;i++)b.writeLong(grid[i]);b.writeBoolean(paint);}
        private static Edit read(RegistryByteBuf b){BlockPos p=b.readBlockPos();long[] a=new long[GridGeometry.WORDS];for(int i=0;i<a.length;i++)a[i]=b.readLong();return new Edit(p,a,b.readBoolean());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public record Preset(BlockPos pos,int[] parameters,boolean paint,int glassColor) implements CustomPayload {
        public static final Id<Preset> ID=new Id<>(Architectura.id("universal_preset"));
        public static final PacketCodec<RegistryByteBuf,Preset> CODEC=PacketCodec.of(Preset::write,Preset::read);
        private void write(RegistryByteBuf b){b.writeBlockPos(pos);for(int i=0;i<8;i++)b.writeInt(parameters[i]);b.writeBoolean(paint);b.writeInt(glassColor);}
        private static Preset read(RegistryByteBuf b){BlockPos p=b.readBlockPos();int[] a=new int[8];for(int i=0;i<8;i++)a[i]=b.readInt();return new Preset(p,a,b.readBoolean(),b.readInt());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public static void init(){
        Blueprints.init();
        PayloadTypeRegistry.playC2S().register(Preset.ID,Preset.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Preset.ID,(packet,context)->{
            var player=context.player();var world=player.getServerWorld();var p=packet.pos();
            var spec=UniversalGeometry.Spec.read(packet.parameters());
            if(spec==null||packet.glassColor()<0||packet.glassColor()>4||!player.isCreative()
                ||player.squaredDistanceTo(p.getX()+.5,p.getY()+.5,p.getZ()+.5)>64
                ||!world.isChunkLoaded(p)||!player.canModifyAt(world,p))return;
            if(!(world.getBlockEntity(p) instanceof ConstructorEntity cell)||cell.isFrame())return;
            var material=cell.material();
            if(packet.paint()&&player.getOffHandStack().getItem() instanceof BlockItem item
                &&item.getBlock()!=Architectura.CONSTRUCTOR&&item.getBlock()!=Architectura.CELL&&item.getBlock()!=Architectura.POSITIONED)
                material=Registries.BLOCK.getId(item.getBlock());
            var plan=UniversalPlacement.calculate(world,p,spec);
            if(!UniversalPlacement.allowed(world,player,p,plan,true)){
                player.sendMessage(Text.translatable("message.architectura.constructor_blocked"),true);return;
            }
            cell.preset(spec,material,packet.glassColor(),plan.mesh());
            UniversalPlacement.applyNeighbors(world,plan);
            player.sendMessage(Text.translatable("message.architectura.constructor_saved"),true);
        });
        PayloadTypeRegistry.playC2S().register(Edit.ID,Edit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Edit.ID,(packet,context)->{
            var player=context.player();var world=player.getServerWorld();var p=packet.pos();
            if(!player.isCreative()||player.squaredDistanceTo(p.getX()+.5,p.getY()+.5,p.getZ()+.5)>64
                ||!world.isChunkLoaded(p)||!player.canModifyAt(world,p)||!GridGeometry.valid(packet.grid()))return;
            if(!(world.getBlockEntity(p) instanceof ConstructorEntity cell)||cell.isFrame())return;
            var material=cell.material();
            if(packet.paint()&&player.getOffHandStack().getItem() instanceof BlockItem item
                &&item.getBlock()!=Architectura.CONSTRUCTOR&&item.getBlock()!=Architectura.CELL&&item.getBlock()!=Architectura.POSITIONED)
                material=Registries.BLOCK.getId(item.getBlock());
            var shape=ConstructorEntity.collision(packet.grid()).offset(p.getX(),p.getY(),p.getZ());
            if(!world.doesNotIntersectEntities(null,shape)){
                player.sendMessage(Text.translatable("message.architectura.constructor_blocked"),true);return;
            }
            cell.edit(packet.grid(),material);
            player.sendMessage(Text.translatable("message.architectura.constructor_saved"),true);
        });
    }
}
