package dev.architectura;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;

public final class TabletNetworking {
    private TabletNetworking(){}
    public record Save(int slot,int[] params,Identifier material,int color) implements CustomPayload {
        public static final Id<Save> ID=new Id<>(Architectura.id("tablet_save"));
        public static final PacketCodec<RegistryByteBuf,Save> CODEC=PacketCodec.of(Save::write,Save::read);
        private void write(RegistryByteBuf b){b.writeInt(slot);for(int i=0;i<8;i++)b.writeInt(params[i]);b.writeIdentifier(material);b.writeInt(color);}
        private static Save read(RegistryByteBuf b){int slot=b.readInt();int[] a=new int[8];for(int i=0;i<8;i++)a[i]=b.readInt();return new Save(slot,a,b.readIdentifier(),b.readInt());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public static void init(){
        PayloadTypeRegistry.playC2S().register(Save.ID,Save.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Save.ID,(packet,context)->{
            var p=context.player();var stack=p.getMainHandStack();
            if(!p.isCreative()||p.isSpectator()||!(stack.getItem() instanceof TabletItem))return;
            var spec=UniversalGeometry.Spec.read(packet.params());
            if(spec==null||packet.slot()<0||packet.slot()>=TabletDesign.SLOTS||packet.color()<0||packet.color()>4||!TabletDesign.allowedMaterial(packet.material()))return;
            TabletDesign.save(stack,packet.slot(),new TabletDesign.Design(spec,packet.material(),packet.color()));
            p.getInventory().markDirty();
            p.currentScreenHandler.sendContentUpdates();
        });
    }
}
