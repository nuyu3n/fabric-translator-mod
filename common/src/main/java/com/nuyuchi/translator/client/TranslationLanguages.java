package com.nuyuchi.translator.client;

import java.util.List;
import java.util.Locale;

/**
 * 翻訳先として選べる言語の一覧。コードは Google 翻訳（GAS の LanguageApp）で使えるもの。
 */
public final class TranslationLanguages {
    /** ゲームの言語設定に合わせる特別なコード。 */
    public static final String AUTO = "auto";

    public record Language(String code, String nativeName, String englishName) {
        public boolean matches(String query) {
            String q = query.toLowerCase(Locale.ROOT).trim();
            if (q.isEmpty()) {
                return true;
            }
            return code.toLowerCase(Locale.ROOT).contains(q)
                    || nativeName.toLowerCase(Locale.ROOT).contains(q)
                    || englishName.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public static final List<Language> ALL = List.of(
            new Language("ja", "日本語", "Japanese"),
            new Language("en", "English", "English"),
            new Language("zh-CN", "简体中文", "Chinese (Simplified)"),
            new Language("zh-TW", "繁體中文", "Chinese (Traditional)"),
            new Language("ko", "한국어", "Korean"),
            new Language("es", "Español", "Spanish"),
            new Language("fr", "Français", "French"),
            new Language("de", "Deutsch", "German"),
            new Language("it", "Italiano", "Italian"),
            new Language("pt", "Português", "Portuguese"),
            new Language("ru", "Русский", "Russian"),
            new Language("uk", "Українська", "Ukrainian"),
            new Language("pl", "Polski", "Polish"),
            new Language("nl", "Nederlands", "Dutch"),
            new Language("sv", "Svenska", "Swedish"),
            new Language("no", "Norsk", "Norwegian"),
            new Language("da", "Dansk", "Danish"),
            new Language("fi", "Suomi", "Finnish"),
            new Language("cs", "Čeština", "Czech"),
            new Language("sk", "Slovenčina", "Slovak"),
            new Language("hu", "Magyar", "Hungarian"),
            new Language("ro", "Română", "Romanian"),
            new Language("bg", "Български", "Bulgarian"),
            new Language("el", "Ελληνικά", "Greek"),
            new Language("tr", "Türkçe", "Turkish"),
            new Language("ar", "العربية", "Arabic"),
            new Language("he", "עברית", "Hebrew"),
            new Language("fa", "فارسی", "Persian"),
            new Language("hi", "हिन्दी", "Hindi"),
            new Language("bn", "বাংলা", "Bengali"),
            new Language("th", "ไทย", "Thai"),
            new Language("vi", "Tiếng Việt", "Vietnamese"),
            new Language("id", "Bahasa Indonesia", "Indonesian"),
            new Language("ms", "Bahasa Melayu", "Malay"),
            new Language("tl", "Filipino", "Filipino"),
            new Language("sr", "Српски", "Serbian"),
            new Language("hr", "Hrvatski", "Croatian"),
            new Language("sl", "Slovenščina", "Slovenian"),
            new Language("lt", "Lietuvių", "Lithuanian"),
            new Language("lv", "Latviešu", "Latvian"),
            new Language("et", "Eesti", "Estonian"),
            new Language("ca", "Català", "Catalan"),
            new Language("eu", "Euskara", "Basque"),
            new Language("gl", "Galego", "Galician"),
            new Language("eo", "Esperanto", "Esperanto"),
            new Language("la", "Latina", "Latin")
    );

    private TranslationLanguages() {
    }

    public static Language find(String code) {
        if (code == null) {
            return null;
        }
        for (Language language : ALL) {
            if (language.code().equalsIgnoreCase(code)) {
                return language;
            }
        }
        return null;
    }

    /**
     * Minecraft の言語コード（例: ja_jp, zh_tw, pt_br）を翻訳 API の言語コードに変換する。
     */
    public static String fromGameLanguage(String gameLanguage) {
        if (gameLanguage == null || gameLanguage.isBlank()) {
            return "en";
        }
        String lower = gameLanguage.toLowerCase(Locale.ROOT);
        switch (lower) {
            case "zh_cn":
                return "zh-CN";
            case "zh_tw", "zh_hk", "lzh":
                return "zh-TW";
            case "nb_no", "nn_no":
                return "no";
            case "fil_ph":
                return "tl";
            default:
                break;
        }
        int underscore = lower.indexOf('_');
        String base = underscore > 0 ? lower.substring(0, underscore) : lower;
        return find(base) != null ? base : "en";
    }
}
