package com.luckytrade;

import com.luckytrade.block.ModBlocks;
import com.luckytrade.screen.CasinoScreenHandler;
import com.luckytrade.screen.ModScreenHandlers;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public class LuckyTrade implements ModInitializer {
    public static final String MOD_ID = "luckytrade";

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModScreenHandlers.register();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL)
                .register(entries -> entries.add(ModBlocks.CASINO_TABLE_ITEM));
        // Таймер вращения колеса: приз выдаётся, когда анимация закончилась
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.currentScreenHandler instanceof CasinoScreenHandler h) h.tickSpin(p);
            }
        });
    }
}
