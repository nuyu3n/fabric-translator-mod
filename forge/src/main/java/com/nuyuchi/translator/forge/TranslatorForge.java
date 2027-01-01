package com.nuyuchi.translator.forge;

import java.nio.file.Path;
import java.util.function.Predicate;

import com.mojang.blaze3d.platform.InputConstants;
import com.nuyuchi.translator.Platform;
import com.nuyuchi.translator.TranslatorModClient;
import com.nuyuchi.translator.client.TooltipTranslator;
import com.nuyuchi.translator.client.gui.TranslatorSettingsScreen;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

/** mods.toml の clientSideOnly=true により、専用サーバーでは読み込まれない。 */
@Mod(TranslatorForge.MOD_ID)
public class TranslatorForge implements Platform {
    public static final String MOD_ID = "chat_translator_mod";

    public TranslatorForge(FMLJavaModLoadingContext context) {
        TranslatorModClient.init(this);

        ConfigScreenHandler.ConfigScreenFactory.register(context,
                (Minecraft client, Screen parent) -> new TranslatorSettingsScreen(parent));
        RegisterKeyMappingsEvent.BUS.addListener(TranslatorForge::registerKeys);

        TickEvent.ClientTickEvent.Post.BUS.addListener(event ->
                TranslatorModClient.onClientTick(Minecraft.getInstance()));
        ItemTooltipEvent.BUS.addListener(event -> TooltipTranslator.onTooltip(event.getToolTip()));
        // true を返すとイベントがキャンセルされ、画面側にキーが渡らない
        ScreenEvent.KeyPressed.Pre.BUS.addListener((Predicate<ScreenEvent.KeyPressed.Pre>) event ->
                TooltipTranslator.onScreenKeyPressed(event.getScreen(), event.getInfo()));
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        KeyMapping.Category.register(TranslatorModClient.KEY_CATEGORY.id());
        TranslatorModClient.TRANSLATE_TOOLTIP_KEY.setKeyConflictContext(KeyConflictContext.GUI);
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
        return key.isActiveAndMatches(InputConstants.getKey(event));
    }
}
