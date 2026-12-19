package com.nuyuchi.translator;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;


import com.mojang.blaze3d.platform.InputConstants;
import com.nuyuchi.translator.client.TooltipTranslator;
import com.nuyuchi.translator.client.TranslationService;
import com.nuyuchi.translator.client.TranslatorConfig;
import com.nuyuchi.translator.client.gui.TranslatorSettingsScreen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public class TranslatorModClient implements ClientModInitializer {

    private static final String TRANSLATE_MARKER_PREFIX = "##TRANSLATE:";
    private static final String TRANSLATE_MARKER_SUFFIX = "##";
    private static final int PENDING_LIMIT = 2000;
    private static final AtomicInteger messageIdCounter = new AtomicInteger(0);
    private static final Map<Integer, String> pendingTranslations = new ConcurrentHashMap<>();

    private static volatile String lastTranslatableText = null;
    /** このMOD自身が出すメッセージ（翻訳結果・エラー）には翻訳ボタンを付けない。描画スレッドでのみ触る。 */
    private static boolean sendingOwnMessage = false;
    private static KeyMapping openSettingsKey;
    private static KeyMapping translateLatestKey;
    private static KeyMapping translateTooltipKey;

    @Override
    public void onInitializeClient() {
        TranslatorMod.LOGGER.info("Translator Client Mod is loading!");
        TranslatorConfig.load();
        registerKeyMappings();
        TooltipTranslator.register(translateTooltipKey);
    }

    private void registerKeyMappings() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(TranslatorMod.MOD_ID, "translator"));

        openSettingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.translator.settings", InputConstants.UNKNOWN.getValue(), category));
        translateLatestKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.translator.translate_latest", InputConstants.UNKNOWN.getValue(), category));
        // 画面（インベントリなど）を開いている時だけ効くので、ゲーム中の T（チャット）とは競合しない
        translateTooltipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.translator.translate_tooltip", InputConstants.KEY_T, category), KeyMappingContext.IN_SCREEN);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettingsKey.consumeClick()) {
                client.gui.setScreen(new TranslatorSettingsScreen(client.gui.screen()));
            }
            while (translateLatestKey.consumeClick()) {
                translateLatestMessage();
            }
            // 画面外で押された分は捨てる（画面内の処理は TooltipTranslator が行う）
            while (translateTooltipKey.consumeClick()) {
                // no-op
            }
        });
    }

    public static void translateLatestMessage() {
        String text = lastTranslatableText;
        if (text == null || text.isBlank()) {
            showErrorMessage(Component.translatable("translator.error.no_message"));
            return;
        }
        translateText(text);
    }

    public static Component withTranslatePrefix(Component original, MessageSignature signature) {
        if (original == null) {
            return Component.empty();
        }

        String plainText = original.getString();
        if (sendingOwnMessage || !shouldAttachTranslateButton(plainText)) {
            return original;
        }

        int messageId = messageIdCounter.incrementAndGet();
        pendingTranslations.put(messageId, plainText);
        pendingTranslations.remove(messageId - PENDING_LIMIT);
        lastTranslatableText = plainText;

        if (!TranslatorConfig.isChatButtonEnabled()) {
            return original;
        }

        String marker = "/" + TRANSLATE_MARKER_PREFIX + messageId + TRANSLATE_MARKER_SUFFIX;
        MutableComponent hoverText = Component.empty()
                .append(Component.translatable("translator.chat.translate_button.hover"))
                .append(Component.literal("\u3000:" + buildPreviewText(plainText)));

        MutableComponent prefix = Component.translatable("translator.chat.translate_button.label")
                .withStyle(Style.EMPTY
                        .withColor(0x777777)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand(marker))
                        .withHoverEvent(new HoverEvent.ShowText(hoverText)));

        MutableComponent prefixSpace = Component.literal(" ")
                .withStyle(Style.EMPTY.withColor(0x777777).withUnderlined(false));

        MutableComponent container = Component.empty();
        container.append(prefix);
        container.append(prefixSpace);
        container.append(original);
        return container;
    }

    private static boolean shouldAttachTranslateButton(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            return false;
        }

        String normalized = plainText.replaceAll("§[0-9a-fA-Fk-oK-OrR]", "").trim();
        return !normalized.isBlank();
    }

    private static void sendOwnMessage(Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        sendingOwnMessage = true;
        try {
            mc.player.sendSystemMessage(message);
        } finally {
            sendingOwnMessage = false;
        }
    }

    public static boolean handleTranslateMarker(String markerCommand) {
        if (markerCommand == null) {
            return false;
        }

        String normalizedCommand = markerCommand.startsWith("/") ? markerCommand.substring(1) : markerCommand;
        if (!normalizedCommand.startsWith(TRANSLATE_MARKER_PREFIX) || !normalizedCommand.endsWith(TRANSLATE_MARKER_SUFFIX)) {
            return false;
        }

        String idText = normalizedCommand.substring(
                TRANSLATE_MARKER_PREFIX.length(),
                normalizedCommand.length() - TRANSLATE_MARKER_SUFFIX.length());

        try {
            String text = pendingTranslations.get(Integer.parseInt(idText));
            if (text != null && !text.isBlank()) {
                translateText(text);
            }
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    public static void translateText(String originalText) {
        if (!TranslatorConfig.isApiConfigured()) {
            showErrorMessage(Component.translatable("translator.error.api_not_configured"));
            return;
        }

        playSound(0.6f, 0.9f);
        String language = TranslatorConfig.getEffectiveTargetLanguage();
        TranslationService.translate(originalText).whenComplete((result, error) -> {
            if (error != null) {
                showErrorMessage(TranslationService.describeError(error));
            } else {
                showTranslationResult(result, language);
            }
        });
    }

    private static void playSound(float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, volume, pitch);
            }
        });
    }

    private static void showTranslationResult(String translatedText, String language) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            var player = mc.player;
            if (player == null) {
                return;
            }
            MutableComponent translationPrefix = Component.translatable("translator.chat.result_prefix", language)
                    .withStyle(Style.EMPTY.withBold(true).withColor(0xFF55FF));
            MutableComponent translationBody = Component.literal(translatedText == null ? "" : translatedText)
                    .withStyle(Style.EMPTY.withColor(0xAAAAAA).withBold(false).withUnderlined(false));

            sendOwnMessage(Component.empty().append(translationPrefix).append(translationBody));
            player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.15f);
        });
    }

    private static String buildPreviewText(String text) {
        if (text == null || text.isBlank()) {
            return "...";
        }

        String normalized = text.trim();
        if (normalized.codePointCount(0, normalized.length()) <= 20) {
            return normalized;
        }
        return normalized.substring(0, normalized.offsetByCodePoints(0, 20)) + "...";
    }

    private static void showErrorMessage(Component message) {
        if (message == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            sendOwnMessage(message);
        });
    }

    /** 設定画面などから、MOD のメッセージとしてチャットに出す。 */
    public static void showInfoMessage(Component message) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> sendOwnMessage(message));
    }
}
