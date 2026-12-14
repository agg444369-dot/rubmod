package ru.rubmod.furniture;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Мебель, часть 1: стул, стол, лампа, кресло. Свой namespace, чтобы не пересекаться с остальным модом. */
public final class Furniture {
    public static final String NS = "rubfurniture";
    private static final List<Item> ITEMS = new ArrayList<>();

    public static Block CHAIR, TABLE, LAMP, ARMCHAIR;

    private Furniture() {}

    public static void init() {
        CHAIR = add("chair", new FurnitureBlock(wood(),
                Block.createCuboidShape(2, 0, 2, 14, 16, 14), 0.5));
        TABLE = add("table", new FurnitureBlock(wood(),
                Block.createCuboidShape(0, 0, 0, 16, 16, 16), 0));
        LAMP = add("lamp", new LampBlock(
                AbstractBlock.Settings.create().mapColor(MapColor.GRAY).strength(0.5f)
                        .sounds(BlockSoundGroup.METAL).nonOpaque()
                        .luminance(s -> s.get(LampBlock.LIT) ? 14 : 0)));
        ARMCHAIR = add("armchair", new FurnitureBlock(
                AbstractBlock.Settings.create().mapColor(MapColor.GRAY).strength(1.0f)
                        .sounds(BlockSoundGroup.WOOL).nonOpaque(),
                Block.createCuboidShape(0, 0, 0, 16, 16, 16), 0.5));

        ItemGroup group = FabricItemGroup.builder()
                .icon(() -> new ItemStack(CHAIR))
                .displayName(Text.literal("Мебель"))
                .entries((ctx, entries) -> ITEMS.forEach(entries::add))
                .build();
        Registry.register(Registries.ITEM_GROUP, Identifier.of(NS, "furniture"), group);

        Seats.init();
    }

    private static AbstractBlock.Settings wood() {
        return AbstractBlock.Settings.create().mapColor(MapColor.BROWN).strength(1.5f)
                .sounds(BlockSoundGroup.WOOD).nonOpaque();
    }

    private static Block add(String name, Block block) {
        Identifier id = Identifier.of(NS, name);
        Registry.register(Registries.BLOCK, id, block);
        Item item = Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        ITEMS.add(item);
        return block;
    }
}
