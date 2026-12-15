package ru.rubmod.property;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import ru.rubmod.RubMod;

/** Недвижимость: регистрация таблички и жезла зон, подключение правил. */
public final class Realty {
    public static Block SIGN;
    public static Item SIGN_ITEM;
    public static Item WAND;

    private Realty() {}

    public static void init() {
        Identifier signId = Identifier.of(RubMod.MOD_ID, "realty_sign");
        SIGN = Registry.register(Registries.BLOCK, signId,
                new RealtySignBlock(AbstractBlock.Settings.create()
                        .strength(1.5f).sounds(BlockSoundGroup.WOOD).nonOpaque()));
        SIGN_ITEM = Registry.register(Registries.ITEM, signId, new BlockItem(SIGN, new Item.Settings()));
        WAND = Registry.register(Registries.ITEM, Identifier.of(RubMod.MOD_ID, "property_wand"),
                new PropertyWandItem(new Item.Settings().maxCount(1)));

        PropertyManager.init();
    }
}
