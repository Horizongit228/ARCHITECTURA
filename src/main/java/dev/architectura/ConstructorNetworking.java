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
    public static void init(){
        PayloadTypeRegistry.playC2S().register(Edit.ID,Edit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Edit.ID,(packet,context)->{
            var player=context.player();var world=player.getServerWorld();var p=packet.pos();
            if(!player.isCreative()||player.squaredDistanceTo(p.getX()+.5,p.getY()+.5,p.getZ()+.5)>64
                ||!world.isChunkLoaded(p)||!player.canModifyAt(world,p)||!GridGeometry.valid(packet.grid()))return;
            if(!(world.getBlockEntity(p) instanceof ConstructorEntity cell))return;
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
