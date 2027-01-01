package com.nuyuchi.translator.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import com.nuyuchi.translator.TranslatorMod;
import com.nuyuchi.translator.TranslatorModClient;

import net.minecraft.client.Minecraft;

/**
 * 設定の読み書き。API URL と言語は以前と同じ txt ファイルに、それ以外は properties に保存する。
 */
public final class TranslatorConfig {
    public static final String PLACEHOLDER_URL = "https://script.google.com/macros/.../exec";

    private static final String URL_FILE = "translator-url.txt";
    private static final String LANG_FILE = "translator-lang.txt";
    private static final String OPTIONS_FILE = "translator-options.properties";

    private static String apiUrl = "";
    private static String targetLanguage = TranslationLanguages.AUTO;
    private static boolean chatButtonEnabled = true;
    private static boolean tooltipHintEnabled = true;

    private TranslatorConfig() {
    }

    private static Path dir() {
        return TranslatorModClient.platform().configDir();
    }

    public static void load() {
        try {
            Path urlFile = dir().resolve(URL_FILE);
            Path langFile = dir().resolve(LANG_FILE);
            Path optionsFile = dir().resolve(OPTIONS_FILE);

            if (Files.exists(urlFile)) {
                apiUrl = Files.readString(urlFile).trim();
            } else {
                Files.writeString(urlFile, PLACEHOLDER_URL);
                TranslatorMod.LOGGER.warn("API URL file created: " + urlFile);
            }

            if (Files.exists(langFile)) {
                String lang = Files.readString(langFile).trim();
                targetLanguage = lang.isEmpty() ? TranslationLanguages.AUTO : lang;
            } else {
                Files.writeString(langFile, targetLanguage);
            }

            if (Files.exists(optionsFile)) {
                Properties props = new Properties();
                try (Reader reader = Files.newBufferedReader(optionsFile, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
                chatButtonEnabled = Boolean.parseBoolean(props.getProperty("chatButton", "true"));
                tooltipHintEnabled = Boolean.parseBoolean(props.getProperty("tooltipHint", "true"));
            } else {
                saveOptions();
            }
        } catch (Exception e) {
            TranslatorMod.LOGGER.error("Configuration loading failed", e);
        }
    }

    public static void save(String url, String language, boolean chatButton, boolean tooltipHint) {
        apiUrl = url == null ? "" : url.trim();
        targetLanguage = language == null || language.isBlank() ? TranslationLanguages.AUTO : language.trim();
        chatButtonEnabled = chatButton;
        tooltipHintEnabled = tooltipHint;
        try {
            Files.writeString(dir().resolve(URL_FILE), apiUrl);
            Files.writeString(dir().resolve(LANG_FILE), targetLanguage);
            saveOptions();
        } catch (Exception e) {
            TranslatorMod.LOGGER.error("Failed to save configuration", e);
        }
        TranslationService.clearCache();
    }

    private static void saveOptions() throws Exception {
        Properties props = new Properties();
        props.setProperty("chatButton", Boolean.toString(chatButtonEnabled));
        props.setProperty("tooltipHint", Boolean.toString(tooltipHintEnabled));
        try (Writer writer = Files.newBufferedWriter(dir().resolve(OPTIONS_FILE), StandardCharsets.UTF_8)) {
            props.store(writer, "Chat Translator Mod options");
        }
    }

    public static String getApiUrl() {
        return apiUrl;
    }

    public static boolean isApiConfigured() {
        return isUsableUrl(apiUrl);
    }

    public static boolean isUsableUrl(String url) {
        return url != null && !url.isBlank() && !url.trim().equals(PLACEHOLDER_URL)
                && (url.startsWith("https://") || url.startsWith("http://"));
    }

    /** 設定値そのもの（"auto" の場合もある）。 */
    public static String getTargetLanguage() {
        return targetLanguage;
    }

    /** 実際に翻訳 API に渡す言語コード。"auto" ならゲームの言語から決める。 */
    public static String getEffectiveTargetLanguage() {
        return resolve(targetLanguage);
    }

    public static String resolve(String language) {
        if (language == null || language.isBlank() || language.equalsIgnoreCase(TranslationLanguages.AUTO)) {
            Minecraft mc = Minecraft.getInstance();
            String game = mc != null && mc.options != null ? mc.options.languageCode : "en_us";
            return TranslationLanguages.fromGameLanguage(game);
        }
        return language;
    }

    public static boolean isChatButtonEnabled() {
        return chatButtonEnabled;
    }

    public static boolean isTooltipHintEnabled() {
        return tooltipHintEnabled;
    }
}
