package com.nuyuchi.translator.neoforge;

import java.nio.file.Path;

import com.nuyuchi.translator.Platform;
import com.nuyuchi.translator.TranslatorModClient;
import com.nuyuchi.translator.client.TooltipTranslator;
import com.nuyuchi.translator.client.gui.TranslatorSettingsScreen;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = TranslatorNeoForge.MOD_ID, dist = Dist.CLIENT)
public class TranslatorNeoForge implements Platform {
    public static final String MOD_ID = "chat_translator_mod";

    public TranslatorNeoForge(IEventBus modBus, ModContainer container) {
        TranslatorModClient.init(this);

        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new TranslatorSettingsScreen(parent));
        modBus.addListener(TranslatorNeoForge::registerKeys);

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) ->
                TranslatorModClient.onClientTick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) ->
                TooltipTranslator.onTooltip(event.getToolTip()));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre event) -> {
            if (TooltipTranslator.onScreenKeyPressed(event.getScreen(), event.getKeyEvent())) {
                event.setCanceled(true);
            }
        });
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        TranslatorModClient.TRANSLATE_TOOLTIP_KEY.setKeyConflictContext(KeyConflictContext.GUI);
        event.registerCategory(TranslatorModClient.KEY_CATEGORY);
        event.register(TranslatorModClient.OPEN_SETTINGS_KEY);
        event.register(TranslatorModClient.TRANSLATE_LATEST_KEY);
        event.register(TranslatorModClient.TRANSLATE_TOOLTIP_KEY);
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean keyMatches(KeyMapping key, KeyEvent event) {
        return key.isActiveAndMatches(event);
    }
}
