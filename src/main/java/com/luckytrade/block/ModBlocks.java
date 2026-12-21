package com.luckytrade.block;

import com.luckytrade.LuckyTrade;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    private static final RegistryKey<Block> BLOCK_KEY = RegistryKey.of(RegistryKeys.BLOCK, LuckyTrade.id("casino_table"));
    private static final RegistryKey<Item> ITEM_KEY = RegistryKey.of(RegistryKeys.ITEM, LuckyTrade.id("casino_table"));

    public static final Block CASINO_TABLE = Registry.register(Registries.BLOCK, BLOCK_KEY,
            new CasinoTableBlock(AbstractBlock.Settings.create().registryKey(BLOCK_KEY)
                    .strength(2.5f).sounds(BlockSoundGroup.WOOD)));
    public static final Item CASINO_TABLE_ITEM = Registry.register(Registries.ITEM, ITEM_KEY,
            new BlockItem(CASINO_TABLE, new Item.Settings().registryKey(ITEM_KEY).useBlockPrefixedTranslationKey()));

    private ModBlocks() {}

    public static void register() {}
}
