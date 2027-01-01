package com.nuyuchi.translator.fabric;

import java.nio.file.Path;

import com.nuyuchi.translator.Platform;
import com.nuyuchi.translator.TranslatorModClient;
import com.nuyuchi.translator.client.TooltipTranslator;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;

public class TranslatorFabric implements ClientModInitializer, Platform {
    @Override
    public void onInitializeClient() {
        TranslatorModClient.init(this);

        KeyMapping.Category.register(TranslatorModClient.KEY_CATEGORY.id());
        KeyMappingHelper.registerKeyMapping(TranslatorModClient.OPEN_SETTINGS_KEY);
        KeyMappingHelper.registerKeyMapping(TranslatorModClient.TRANSLATE_LATEST_KEY);
        KeyMappingHelper.registerKeyMapping(TranslatorModClient.TRANSLATE_TOOLTIP_KEY, KeyMappingContext.IN_SCREEN);

        ClientTickEvents.END_CLIENT_TICK.register(TranslatorModClient::onClientTick);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> TooltipTranslator.onTooltip(lines));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                ScreenKeyboardEvents.allowKeyPress(screen).register(
                        (s, event) -> !TooltipTranslator.onScreenKeyPressed(s, event)));
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean keyMatches(KeyMapping key, KeyEvent event) {
        return KeyMappingHelper.isActiveAndMatches(key, event);
    }
}
