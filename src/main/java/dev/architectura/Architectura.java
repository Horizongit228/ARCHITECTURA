package dev.architectura;

import com.google.gson.Gson;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class Architectura implements ModInitializer {
    public static final String ID = "architectura";
    public static final Map<String, ArchitecturalBlock> BLOCKS = new LinkedHashMap<>();
    private static final java.util.Set<String> LEGACY_SHAPES = new java.util.HashSet<>();
    public static final Map<String,FrameItem> FRAMES=new LinkedHashMap<>();
    public record FrameDefinition(String id,String en,String ru,String model,int[] params){}
    public static PositionedBlock POSITIONED;
    public static BlockEntityType<PositionedEntity> POSITIONED_TYPE;
    public static MultipartCell CELL;
    public static ConstructorBlock CONSTRUCTOR;
    public static BlockEntityType<ConstructorEntity> CONSTRUCTOR_TYPE;
    public static BlockEntityType<MultipartEntity> CELL_TYPE;
    public record Material(String id, String en, String ru, String texture, boolean wood) {}
    public record Shape(String id, String en, String ru, int[][] boxes, int connectionWidth, int connectionHeight, String joinProfile, String spatialFamily, boolean legacy, int diagonalWidth) {}
    public record Catalog(Material[] materials, Shape[] shapes) {}

    public static Identifier id(String path) { return Identifier.of(ID, path); }
    public static String key(String material, String shape) { return material + "_" + shape; }

    @Override public void onInitialize() {
        Catalog catalog;
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                Architectura.class.getResourceAsStream("/architectura_catalog.json")), StandardCharsets.UTF_8)) {
            catalog = new Gson().fromJson(reader, Catalog.class);
        } catch (Exception e) { throw new IllegalStateException("Cannot load architecture catalog", e); }
        for (Material material : catalog.materials()) {
            Block base = Registries.BLOCK.get(Identifier.ofVanilla(material.id()));
            for (Shape shape : catalog.shapes()) {
                if(shape.legacy())LEGACY_SHAPES.add(shape.id());
                String name = key(material.id(), shape.id());
                var settings = AbstractBlock.Settings.copy(base).nonOpaque();
                if (shape.id().startsWith("diagonal_") || shape.id().startsWith("slope_")
                        || "spatial".equals(shape.joinProfile()) || "roof".equals(shape.joinProfile()) || "window".equals(shape.joinProfile())) {
                    settings.solidBlock((state,world,pos)->false)
                            .blockVision((state,world,pos)->false)
                            .suffocates((state,world,pos)->false);
                }
                ArchitecturalBlock block = shape.connectionWidth() > 0
                        ? new ConnectedWallBlock(material.id(), shape, settings)
                        : "window".equals(shape.joinProfile()) ? new WindowJoinBlock(material.id(),shape,settings)
                        : "spatial".equals(shape.joinProfile()) ? new SpatialJoinBlock(material.id(),shape,settings)
                        : "roof".equals(shape.joinProfile()) ? new RoofJoinBlock(material.id(),shape,settings)
                        : shape.joinProfile()!=null ? new AdaptiveJoinBlock(material.id(),shape,settings)
                        : new ArchitecturalBlock(material.id(), shape, settings);
                Registry.register(Registries.BLOCK, id(name), block);
                Registry.register(Registries.ITEM, id(name), new ArchitecturalBlockItem(block, new Item.Settings()));
                BLOCKS.put(name, block);
            }
        }
        CELL = Registry.register(Registries.BLOCK, id("multipart_cell"), new MultipartCell(AbstractBlock.Settings.create().strength(1.5f).nonOpaque().dynamicBounds().dropsNothing().pistonBehavior(PistonBehavior.BLOCK)));
        CELL_TYPE = Registry.register(Registries.BLOCK_ENTITY_TYPE, id("multipart_cell"), FabricBlockEntityTypeBuilder.create(MultipartEntity::new, CELL).build());
        CONSTRUCTOR=Registry.register(Registries.BLOCK,id("constructor_block"),new ConstructorBlock(AbstractBlock.Settings.create().strength(1.5f).nonOpaque().dynamicBounds().dropsNothing().pistonBehavior(PistonBehavior.BLOCK).solidBlock((state,world,pos)->false).blockVision((state,world,pos)->false).suffocates((state,world,pos)->false)));
        CONSTRUCTOR_TYPE=Registry.register(Registries.BLOCK_ENTITY_TYPE,id("constructor_block"),FabricBlockEntityTypeBuilder.create(ConstructorEntity::new,CONSTRUCTOR).build());
        Registry.register(Registries.ITEM,id("constructor_block"),new BlockItem(CONSTRUCTOR,new Item.Settings()));
        POSITIONED=Registry.register(Registries.BLOCK,id("positioned_block"),new PositionedBlock(AbstractBlock.Settings.create().strength(1.5f).nonOpaque().dynamicBounds().pistonBehavior(PistonBehavior.BLOCK).solidBlock((state,world,pos)->false).blockVision((state,world,pos)->false).suffocates((state,world,pos)->false)));
        POSITIONED_TYPE=Registry.register(Registries.BLOCK_ENTITY_TYPE,id("positioned_block"),FabricBlockEntityTypeBuilder.create(PositionedEntity::new,POSITIONED).build());
        Registry.register(Registries.ITEM,id("architect_tablet"),new Item(new Item.Settings().maxCount(1)));
        try(var reader=new InputStreamReader(Objects.requireNonNull(Architectura.class.getResourceAsStream("/architectura_frames.json")),StandardCharsets.UTF_8)){
            for(FrameDefinition d:new Gson().fromJson(reader,FrameDefinition[].class)){
                var spec=UniversalGeometry.Spec.read(d.params());if(spec==null)throw new IllegalArgumentException(d.id());
                FRAMES.put(d.id(),Registry.register(Registries.ITEM,id("frame_"+d.id()),new FrameItem(d.id(),spec,new Item.Settings())));
            }
        }catch(Exception ex){throw new IllegalStateException("Frame catalog",ex);}
        FrameMaterials.init();
        Registry.register(Registries.ITEM_GROUP,id("frames"),FabricItemGroup.builder().displayName(Text.translatable("itemGroup.architectura.frames"))
            .icon(()->new ItemStack(FRAMES.get("wall"))).entries((context,entries)->FRAMES.values().forEach(entries::add)).build());
        ConstructorNetworking.init();
        UniversalLinks.init();
        BuildingControls.init();
        // Keep old item IDs inert for save compatibility. No use behavior, recipes or creative entries.
        for(String legacy:new String[]{"precision_chisel","micro_chisel","positioner","scaler","architect_hammer","material_brush"})
            Registry.register(Registries.ITEM,id(legacy),new Item(new Item.Settings().maxCount(1)));
        registerGroup("structures", "stone_column", false);
        registerGroup("interiors", "oak_planks_table", true);
    }
    private static void registerGroup(String name, String icon, boolean interior) {
        ItemGroup group = FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.architectura." + name))
                .icon(() -> new ItemStack(BLOCKS.get(icon)))
                .entries((context, entries) -> {
                    for (ArchitecturalBlock block : BLOCKS.values()) {
                        if (LEGACY_SHAPES.contains(block.shapeId())) continue;
                        boolean furniture = switch (block.shapeId()) {
                            case "table", "bench", "shelf", "wall_cladding", "skirting", "lattice", "chair", "cabinet", "shutter", "planter", "counter", "seat", "side_table", "bookcase_frame", "lectern_stand", "display_plinth", "planter_trough", "console_table", "display_shelf", "garden_basin" -> true;
                            default -> false;
                        };
                        if (furniture == interior) entries.add(block);
                    }

                }).build();
        Registry.register(Registries.ITEM_GROUP, id(name), group);
    }
}
