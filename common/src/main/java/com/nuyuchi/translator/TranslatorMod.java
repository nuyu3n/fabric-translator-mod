package com.nuyuchi.translator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 全ローダー共通の定数。 */
public final class TranslatorMod {
    /** アセットの名前空間。Forge / NeoForge の MOD ID はハイフンを使えないため chat_translator_mod になる。 */
    public static final String MOD_ID = "chat-translator-mod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private TranslatorMod() {
    }
}
