package dev.architectura;

import com.google.gson.Gson;
import net.fabricmc.api.ModInitializer;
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
    public static Item HAMMER, BRUSH;
    public record Material(String id, String en, String ru, String texture, boolean wood) {}
    public record Shape(String id, String en, String ru, int[][] boxes) {}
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
                String name = key(material.id(), shape.id());
                ArchitecturalBlock block = new ArchitecturalBlock(material.id(), shape,
                        AbstractBlock.Settings.copy(base).nonOpaque());
                Registry.register(Registries.BLOCK, id(name), block);
                Registry.register(Registries.ITEM, id(name), new BlockItem(block, new Item.Settings()));
                BLOCKS.put(name, block);
            }
        }
        HAMMER = Registry.register(Registries.ITEM, id("architect_hammer"), new ArchitectTool(false));
        BRUSH = Registry.register(Registries.ITEM, id("material_brush"), new ArchitectTool(true));
        registerGroup("structures", "stone_column", false);
        registerGroup("interiors", "oak_planks_table", true);
    }
    private static void registerGroup(String name, String icon, boolean interior) {
        ItemGroup group = FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.architectura." + name))
                .icon(() -> new ItemStack(BLOCKS.get(icon)))
                .entries((context, entries) -> {
                    for (ArchitecturalBlock block : BLOCKS.values()) {
                        boolean furniture = switch (block.shapeId()) {
                            case "table", "bench", "shelf", "panel", "skirting", "lattice" -> true;
                            default -> false;
                        };
                        if (furniture == interior) entries.add(block);
                    }
                    if (!interior) { entries.add(HAMMER); entries.add(BRUSH); }
                }).build();
        Registry.register(Registries.ITEM_GROUP, id(name), group);
    }
}
