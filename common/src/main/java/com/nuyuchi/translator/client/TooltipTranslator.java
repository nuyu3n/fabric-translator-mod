package com.nuyuchi.translator.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.nuyuchi.translator.TranslatorModClient;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;

/**
 * アイテムにカーソルを合わせてキーを押すと、そのツールチップ（説明文）を翻訳してツールチップの下に表示する。
 * もう一度押すと翻訳を隠す。
 */
public final class TooltipTranslator {
    /** キーを押した時点で「今ホバーしている」とみなすツールチップの鮮度。 */
    private static final long HOVER_WINDOW_MS = 300;
    private static final int MAX_LINE_WIDTH = 220;

    private static volatile String lastTooltipText = null;
    private static volatile long lastTooltipAt = 0;

    /** 翻訳を表示中のツールチップ（原文で識別）。 */
    private static final Set<String> SHOWN = ConcurrentHashMap.newKeySet();
    /** 翻訳中のもの。 */
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    /** 失敗したものとその理由。 */
    private static final Map<String, Component> ERRORS = new ConcurrentHashMap<>();

    private TooltipTranslator() {
    }

    /**
     * 画面を開いている時のキー入力。翻訳に使った（＝画面側に渡さない）なら true。
     */
    public static boolean onScreenKeyPressed(Screen screen, KeyEvent event) {
        if (!TranslatorModClient.platform().keyMatches(TranslatorModClient.TRANSLATE_TOOLTIP_KEY, event) || isTyping(screen)) {
            return false;
        }
        // ツールチップが出ている時だけキーを横取りする
        return toggleHovered();
    }

    private static boolean isTyping(Screen screen) {
        return screen.getFocused() instanceof EditBox;
    }

    /** アイテムのツールチップが組み立てられるたびに呼ばれ、翻訳やキー案内の行を足す。 */
    public static void onTooltip(List<Component> lines) {
        Minecraft mc = Minecraft.getInstance();
        // 検索用の索引づくりなど、画面に出さない呼び出しは別スレッドで来るので無視する
        if (mc == null || !mc.isSameThread() || lines.isEmpty()) {
            return;
        }

        String original = joinLines(lines);
        if (original.isBlank()) {
            return;
        }
        lastTooltipText = original;
        lastTooltipAt = System.currentTimeMillis();

        if (SHOWN.contains(original)) {
            appendTranslation(mc, original, lines);
        } else if (TranslatorConfig.isTooltipHintEnabled() && !TranslatorModClient.TRANSLATE_TOOLTIP_KEY.isUnbound()) {
            lines.add(Component.translatable("translator.tooltip.hint",
                            TranslatorModClient.TRANSLATE_TOOLTIP_KEY.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void appendTranslation(Minecraft mc, String original, List<Component> lines) {
        String language = TranslatorConfig.getEffectiveTargetLanguage();
        lines.add(Component.translatable("translator.tooltip.header", language)
                .withStyle(Style.EMPTY.withColor(0xFF55FF).withBold(true)));

        String translated = TranslationService.getCached(original);
        if (translated != null) {
            for (String line : translated.split("\\R")) {
                if (line.isBlank()) {
                    continue;
                }
                // 長い行は折り返す（ツールチップが画面からはみ出さないように）
                mc.font.getSplitter().splitLines(line, MAX_LINE_WIDTH, Style.EMPTY)
                        .forEach(part -> lines.add(Component.literal(part.getString(Integer.MAX_VALUE)).withStyle(ChatFormatting.GRAY)));
            }
        } else if (ERRORS.containsKey(original)) {
            lines.add(ERRORS.get(original).copy().withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable("translator.tooltip.translating")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (!PENDING.contains(original)) {
                request(original);
            }
        }
    }

    /** ホバー中のツールチップの翻訳表示を切り替える。ホバー中のものが無ければ false。 */
    private static boolean toggleHovered() {
        String text = lastTooltipText;
        if (text == null || System.currentTimeMillis() - lastTooltipAt > HOVER_WINDOW_MS) {
            return false;
        }

        if (SHOWN.remove(text)) {
            return true;
        }

        ERRORS.remove(text);
        SHOWN.add(text);
        if (TranslationService.getCached(text) == null) {
            request(text);
        }
        playSound(0.9f);
        return true;
    }

    private static void request(String text) {
        PENDING.add(text);
        TranslationService.translate(text).whenComplete((result, error) -> {
            PENDING.remove(text);
            if (error != null) {
                ERRORS.put(text, TranslationService.describeError(error));
            } else {
                playSound(1.15f);
            }
        });
    }

    private static void playSound(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, pitch);
            }
        });
    }

    private static String joinLines(List<Component> lines) {
        List<String> parts = new ArrayList<>(lines.size());
        for (Component line : lines) {
            String s = line.getString();
            if (!s.isBlank()) {
                parts.add(s);
            }
        }
        return String.join("\n", parts);
    }

    /** 設定変更時などに表示状態をリセットする。 */
    public static void reset() {
        SHOWN.clear();
        ERRORS.clear();
    }
}
