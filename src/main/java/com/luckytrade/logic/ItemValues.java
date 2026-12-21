package com.luckytrade.logic;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Ценность предметов: 1.0 ~ один булыжник. Баланс меняется в таблицах ниже. */
public final class ItemValues {
    private static final Map<String, Double> BASE = new HashMap<>();
    private static final Map<Item, Double> CACHE = new ConcurrentHashMap<>();
    private static volatile List<Item> targets;

    private static final Set<String> BLOCKED = Set.of(
            "air", "barrier", "bedrock", "command_block", "chain_command_block", "repeating_command_block",
            "command_block_minecart", "structure_block", "structure_void", "jigsaw", "light", "debug_stick",
            "knowledge_book", "spawner", "trial_spawner", "vault", "end_portal_frame", "reinforced_deepslate",
            "budding_amethyst", "petrified_oak_slab", "farmland", "dirt_path", "frogspawn", "chorus_plant",
            "test_block", "test_instance_block", "filled_map");
    /** Без данных эти предметы выпадали бы «пустыми», поэтому их нельзя выиграть. */
    private static final Set<String> NOT_PRIZE = Set.of(
            "potion", "splash_potion", "lingering_potion", "tipped_arrow", "enchanted_book", "written_book");

    private static final Map<String, Double> MATERIAL = Map.of(
            "wooden", 0.5, "stone", 1.0, "iron", 14.0, "golden", 32.0,
            "diamond", 140.0, "leather", 4.0, "chainmail", 10.0);
    private static final Map<String, Integer> PIECES = Map.of(
            "sword", 2, "pickaxe", 3, "axe", 3, "shovel", 1, "hoe", 2,
            "helmet", 5, "chestplate", 8, "leggings", 7, "boots", 4);
    private static final Map<String, Double> ORES = Map.of(
            "coal", 7.0, "iron", 16.0, "copper", 7.0, "gold", 35.0, "redstone", 12.0,
            "lapis", 14.0, "diamond", 150.0, "emerald", 100.0, "nether_gold", 28.0, "nether_quartz", 11.0);

    static {
        String table = """
            cobblestone=1 dirt=1 stone=1.5 sand=1 gravel=1 netherrack=0.5 cobbled_deepslate=1.5 obsidian=12 crying_obsidian=25
            coal=5 charcoal=4 raw_copper=4 copper_ingot=5 raw_iron=12 iron_ingot=14 iron_nugget=1.5
            raw_gold=28 gold_ingot=32 gold_nugget=3.5 lapis_lazuli=7 redstone=5 quartz=9 amethyst_shard=12
            diamond=140 emerald=90 netherite_scrap=320 netherite_ingot=1600 ancient_debris=340
            flint=2 clay_ball=2 brick=3 glowstone_dust=5 glowstone=20
            string=2 leather=4 rabbit_hide=3 feather=2 bone=2.5 gunpowder=6 slime_ball=8 ender_pearl=45 ender_eye=70
            blaze_rod=28 blaze_powder=14 ghast_tear=80 magma_cream=15 phantom_membrane=30 prismarine_shard=8
            prismarine_crystals=10 nautilus_shell=220 heart_of_the_sea=1500 shulker_shell=320 turtle_scute=25
            armadillo_scute=20 breeze_rod=50 echo_shard=150
            nether_star=3500 elytra=4500 totem_of_undying=1300 trident=2000 golden_apple=160
            enchanted_golden_apple=2800 beacon=4800 conduit=2800 dragon_egg=12000 dragon_head=6000
            wither_skeleton_skull=900 skeleton_skull=250 zombie_head=250 creeper_head=250 piglin_head=400
            sponge=40 wet_sponge=35 sea_lantern=25 experience_bottle=60 name_tag=90 saddle=150 lead=15
            enchanted_book=150 netherite_upgrade_smithing_template=1000 mace=2500 heavy_core=800
            recovery_compass=500 end_crystal=400 respawn_anchor=200 lodestone=1700 shulker_box=700
            enchanting_table=500 anvil=450 ender_chest=170 sniffer_egg=400 goat_horn=120 ominous_bottle=80
            trial_key=100 ominous_trial_key=300 diamond_horse_armor=350 iron_horse_armor=60
            golden_horse_armor=120 wolf_armor=80 turtle_helmet=150
            bucket=42 water_bucket=45 lava_bucket=55 shield=30 bow=8 crossbow=40 fishing_rod=5 flint_and_steel=18
            shears=28 compass=70 clock=150 spyglass=40 bundle=30 brewing_stand=30 cauldron=100 hopper=85
            tnt=35 piston=25 sticky_piston=35 cake=25 golden_carrot=40
            """;
        for (String pair : table.trim().split("\\s+")) {
            String[] kv = pair.split("=");
            BASE.put(kv[0], Double.parseDouble(kv[1]));
        }
        String[][] nine = {{"iron_block","iron_ingot"},{"gold_block","gold_ingot"},{"diamond_block","diamond"},
                {"emerald_block","emerald"},{"lapis_block","lapis_lazuli"},{"redstone_block","redstone"},
                {"coal_block","coal"},{"copper_block","copper_ingot"},{"netherite_block","netherite_ingot"},
                {"raw_iron_block","raw_iron"},{"raw_gold_block","raw_gold"},{"raw_copper_block","raw_copper"}};
        for (String[] n : nine) BASE.put(n[0], BASE.get(n[1]) * 9);
    }

    private ItemValues() {}

    public static boolean isBlocked(Item item) {
        if (item == Items.AIR) return true;
        Identifier id = Registries.ITEM.getId(item);
        if (!id.getNamespace().equals("minecraft")) return false;
        String p = id.getPath();
        return BLOCKED.contains(p) || p.contains("spawn_egg") || p.contains("infested_");
    }

    public static boolean isStakeable(ItemStack stack) {
        if (stack.isEmpty() || isBlocked(stack.getItem())) return false;
        // Полные шалкеры и мешки не принимаем, чтобы содержимое не пропало
        var box = stack.get(DataComponentTypes.CONTAINER);
        if (box != null && box.iterateNonEmpty().iterator().hasNext()) return false;
        var bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
        return bundle == null || bundle.isEmpty();
    }

    public static double unitValue(Item item) {
        return CACHE.computeIfAbsent(item, ItemValues::compute);
    }

    private static double compute(Item item) {
        Identifier id = Registries.ITEM.getId(item);
        if (!id.getNamespace().equals("minecraft")) return fallback(item);
        String p = id.getPath();
        Double d = BASE.get(p);
        if (d != null) return d;
        int us = p.indexOf('_');
        if (us > 0) {
            String mat = p.substring(0, us);
            Integer n = PIECES.get(p.substring(us + 1));
            if (n != null) {
                if (mat.equals("netherite")) return n * MATERIAL.get("diamond") + BASE.get("netherite_ingot");
                Double m = MATERIAL.get(mat);
                if (m != null) return n * m + 0.5;
            }
        }
        if (p.endsWith("_ore")) {
            Double o = ORES.get(p.substring(0, p.length() - 4).replace("deepslate_", ""));
            if (o != null) return o;
        }
        return fallback(item);
    }

    private static double fallback(Item item) {
        int max = item.getMaxCount();
        double base = max >= 64 ? 2 : max >= 16 ? 6 : 10;
        return base * switch (item.getDefaultStack().getRarity()) {
            case COMMON -> 1.0;
            case UNCOMMON -> 6.0;
            case RARE -> 25.0;
            case EPIC -> 90.0;
        };
    }

    /** Количество, износ (до -70%) и чары (+25 за уровень). */
    public static double stackValue(ItemStack stack) {
        if (!isStakeable(stack)) return 0;
        double unit = unitValue(stack.getItem());
        if (stack.isDamageable() && stack.getMaxDamage() > 0) {
            unit *= 1.0 - 0.7 * stack.getDamage() / stack.getMaxDamage();
        }
        unit += bonus(stack.get(DataComponentTypes.ENCHANTMENTS)) + bonus(stack.get(DataComponentTypes.STORED_ENCHANTMENTS));
        return unit * stack.getCount();
    }

    private static double bonus(ItemEnchantmentsComponent ench) {
        double sum = 0;
        if (ench != null) for (RegistryEntry<Enchantment> e : ench.getEnchantments()) sum += ench.getLevel(e) * 25.0;
        return sum;
    }

    /** Все возможные призы от дешёвых к дорогим, порядок одинаков на клиенте и сервере. */
    public static List<Item> targets() {
        List<Item> t = targets;
        if (t == null) {
            List<Item> list = new ArrayList<>();
            for (Item item : Registries.ITEM) {
                if (!isBlocked(item) && !NOT_PRIZE.contains(Registries.ITEM.getId(item).getPath())) list.add(item);
            }
            list.sort(Comparator.<Item>comparingDouble(ItemValues::unitValue)
                    .thenComparing(i -> Registries.ITEM.getId(i).toString()));
            targets = t = List.copyOf(list);
        }
        return t;
    }
}
