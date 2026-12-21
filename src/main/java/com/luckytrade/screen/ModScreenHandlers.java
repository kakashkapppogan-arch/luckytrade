package com.luckytrade.screen;

import com.luckytrade.LuckyTrade;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;

public final class ModScreenHandlers {
    public static final ScreenHandlerType<CasinoScreenHandler> CASINO = Registry.register(
            Registries.SCREEN_HANDLER, LuckyTrade.id("casino"),
            new ScreenHandlerType<>(CasinoScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

    private ModScreenHandlers() {}

    public static void register() {}
}
