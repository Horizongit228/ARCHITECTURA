package dev.architectura;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItem;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Six bounded, independently saved projects in the tablet's item component. */
public final class TabletDesign {
    public static final int SLOTS=6;
    public record Design(UniversalGeometry.Spec spec,Identifier material,int glass){
        public Design withSpec(UniversalGeometry.Spec s){return new Design(s,material,glass);}
    }
    private TabletDesign(){}
    public static boolean allowedMaterial(Identifier id){
        if(id==null||!Registries.BLOCK.containsId(id))return false;
        Block b=Registries.BLOCK.get(id);
        return b!=Blocks.AIR&&b!=Architectura.CONSTRUCTOR&&b!=Architectura.CELL&&b!=Architectura.POSITIONED
            &&b.asItem() instanceof BlockItem&&!(b instanceof ArchitecturalBlock);
    }
    public static Design defaultDesign(){return new Design(UniversalGeometry.Spec.preset(0),Identifier.ofVanilla("stone"),0);}
    private static NbtCompound data(ItemStack stack){return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA,NbtComponent.DEFAULT).copyNbt();}
    public static int active(ItemStack stack){return Math.max(0,Math.min(SLOTS-1,data(stack).getInt("ActiveProject")));}
    public static Design read(ItemStack stack,int slot){
        if(slot<0||slot>=SLOTS)return defaultDesign();
        var n=data(stack).getCompound("Project"+slot);
        var spec=UniversalGeometry.Spec.read(n.getIntArray("Shape"));
        var id=Identifier.tryParse(n.getString("Material"));
        return new Design(spec==null?UniversalGeometry.Spec.preset(0):spec,allowedMaterial(id)?id:Identifier.ofVanilla("stone"),Math.max(0,Math.min(4,n.getInt("Glass"))));
    }
    public static Design read(ItemStack stack){return read(stack,active(stack));}
    public static void save(ItemStack stack,int slot,Design design){
        if(slot<0||slot>=SLOTS||!design.spec().valid()||!allowedMaterial(design.material())||design.glass()<0||design.glass()>4)return;
        var root=data(stack);var n=new NbtCompound();
        n.putIntArray("Shape",design.spec().data());n.putString("Material",design.material().toString());n.putInt("Glass",design.glass());
        root.put("Project"+slot,n);root.putInt("ActiveProject",slot);
        stack.set(DataComponentTypes.CUSTOM_DATA,NbtComponent.of(root));
    }
}
