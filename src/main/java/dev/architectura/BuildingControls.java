package dev.architectura;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class BuildingControls {
    public record Choice(int facing,int alignment){}
    private static final Choice DEFAULT=new Choice(-1,0);
    // Client and server have distinct player objects, including in singleplayer.
    private static final Map<PlayerEntity,Choice> CHOICES=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Direction[] DIRECTIONS={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    public static Choice choice(PlayerEntity p){return p==null?DEFAULT:CHOICES.getOrDefault(p,DEFAULT);}
    public static void set(PlayerEntity p,Choice c){
        if(p!=null&&c.facing>=-1&&c.facing<4&&c.alignment>=0&&c.alignment<=5)CHOICES.put(p,c);
    }
    public static int index(Direction d){return switch(d){case EAST->1;case SOUTH->2;case WEST->3;default->0;};}
    public static Direction direction(int i){return DIRECTIONS[Math.floorMod(i,4)];}
    public record Settings(int facing,int alignment) implements CustomPayload {
        public static final Id<Settings> ID=new Id<>(Architectura.id("building_settings"));
        public static final PacketCodec<RegistryByteBuf,Settings> CODEC=PacketCodec.of(Settings::write,Settings::read);
        private void write(RegistryByteBuf b){b.writeInt(facing);b.writeInt(alignment);}
        private static Settings read(RegistryByteBuf b){return new Settings(b.readInt(),b.readInt());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public record Rotate(BlockPos pos,boolean reverse) implements CustomPayload {
        public static final Id<Rotate> ID=new Id<>(Architectura.id("building_rotate"));
        public static final PacketCodec<RegistryByteBuf,Rotate> CODEC=PacketCodec.of(Rotate::write,Rotate::read);
        private void write(RegistryByteBuf b){b.writeBlockPos(pos);b.writeBoolean(reverse);}
        private static Rotate read(RegistryByteBuf b){return new Rotate(b.readBlockPos(),b.readBoolean());}
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    public static BlockState refresh(BlockState state,BlockView world,BlockPos pos){
        var b=state.getBlock();
        if(b instanceof ConnectedWallBlock wall)return wall.refresh(state,world,pos);
        if(b instanceof AdaptiveJoinBlock join)return join.refresh(state,world,pos);
        if(b instanceof SpatialJoinBlock spatial)return spatial.refresh(state,world,pos);
        if(b instanceof RoofJoinBlock roof)return roof.refresh(state,world,pos);
        if(b instanceof WindowJoinBlock window)return window.refresh(state,world,pos);
        return state;
    }
    public static void init(){
        PayloadTypeRegistry.playC2S().register(Settings.ID,Settings.CODEC);
        PayloadTypeRegistry.playC2S().register(Rotate.ID,Rotate.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Settings.ID,(packet,context)->
            set(context.player(),new Choice(packet.facing(),packet.alignment())));
        ServerPlayNetworking.registerGlobalReceiver(Rotate.ID,(packet,context)->{
            var p=context.player();var world=p.getServerWorld();var pos=packet.pos();
            if(!p.getMainHandStack().isEmpty()||!world.isChunkLoaded(pos)||!p.canModifyAt(world,pos)||p.isSpectator())return;
            var hit=p.raycast(p.getBlockInteractionRange(),1f,false);
            if(!(hit instanceof BlockHitResult blockHit)||hit.getType()!=HitResult.Type.BLOCK||!blockHit.getBlockPos().equals(pos))return;
            var rotation=packet.reverse()?BlockRotation.COUNTERCLOCKWISE_90:BlockRotation.CLOCKWISE_90;
            var state=world.getBlockState(pos);
            if(world.getBlockEntity(pos) instanceof ConstructorEntity design){
                if(!p.isCreative()&&!design.isFrame())return;
                int turns=packet.reverse()?3:1;
                if(design.spec()!=null){
                    var next=design.spec().rotate(turns*2);
                    var plan=UniversalPlacement.calculate(world,pos,next);
                    if(UniversalPlacement.allowed(world,p,pos,plan,true)){
                        design.preset(next,design.material(),design.glassColor(),plan.mesh());
                        UniversalPlacement.applyNeighbors(world,plan);
                    }
                }else{
                    long[] grid=design.grid();for(int i=0;i<turns;i++)grid=GridGeometry.rotate(grid);
                    if(world.doesNotIntersectEntities(null,ConstructorEntity.collision(grid).offset(pos.getX(),pos.getY(),pos.getZ())))design.edit(grid,design.material());
                }
            }else if(world.getBlockEntity(pos) instanceof PositionedEntity e && e.source()!=null){
                var next=e.source().rotate(rotation);
                var geometry=PositionedEntity.geometry(next,e.alignment(),world,pos);
                if(world.doesNotIntersectEntities(null,geometry.shape().offset(pos.getX(),pos.getY(),pos.getZ())))e.set(next,e.alignment());
            }else if(state.getBlock() instanceof ArchitecturalBlock){
                var next=refresh(state.rotate(rotation),world,pos);
                if(world.canPlace(next,pos,ShapeContext.of(p))){
                    world.setBlockState(pos,next,Block.NOTIFY_ALL);
                    if(state.getBlock() instanceof SpatialJoinBlock)SpatialJoinBlock.scheduleNearby(world,pos);
                }
            }
        });
    }
}
