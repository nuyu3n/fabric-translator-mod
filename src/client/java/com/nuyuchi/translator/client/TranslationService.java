package com.nuyuchi.translator.client;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

import com.nuyuchi.translator.TranslatorMod;

import net.minecraft.network.chat.Component;

/**
 * 翻訳 API（GAS など）への問い合わせとキャッシュ。チャット・ツールチップ・接続テストから共通で使う。
 */
public final class TranslationService {
    private static final int CACHE_LIMIT = 2000;
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<String>> IN_FLIGHT = new ConcurrentHashMap<>();

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** 失敗理由をプレイヤーに見せる文言つきの例外。 */
    public static final class TranslationException extends RuntimeException {
        private final transient Component userMessage;

        public TranslationException(Component userMessage) {
            super(userMessage.getString());
            this.userMessage = userMessage;
        }

        public Component userMessage() {
            return userMessage;
        }
    }

    private TranslationService() {
    }

    /** 現在の設定で翻訳する。 */
    public static CompletableFuture<String> translate(String text) {
        return translate(text, TranslatorConfig.getApiUrl(), TranslatorConfig.getEffectiveTargetLanguage());
    }

    public static CompletableFuture<String> translate(String text, String apiUrl, String targetLanguage) {
        if (text == null || text.isBlank()) {
            return CompletableFuture.failedFuture(
                    new TranslationException(Component.translatable("translator.error.no_message")));
        }
        if (!TranslatorConfig.isUsableUrl(apiUrl)) {
            return CompletableFuture.failedFuture(
                    new TranslationException(Component.translatable("translator.error.api_not_configured")));
        }

        String key = cacheKey(text, apiUrl, targetLanguage);
        String cached = CACHE.get(key);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        // 同じ文の翻訳が進行中なら相乗りする（キー連打やツールチップの再描画対策）
        return IN_FLIGHT.computeIfAbsent(key, k -> CompletableFuture
                .supplyAsync(() -> request(text, apiUrl.trim(), targetLanguage))
                .whenComplete((result, error) -> {
                    IN_FLIGHT.remove(k);
                    if (result != null) {
                        if (CACHE.size() > CACHE_LIMIT) {
                            CACHE.clear();
                        }
                        CACHE.put(k, result);
                    }
                }));
    }

    public static String getCached(String text) {
        return CACHE.get(cacheKey(text, TranslatorConfig.getApiUrl(), TranslatorConfig.getEffectiveTargetLanguage()));
    }

    public static void clearCache() {
        CACHE.clear();
    }

    /** CompletableFuture の失敗をプレイヤー向けの文言に変換する。 */
    public static Component describeError(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof TranslationException te) {
            return te.userMessage();
        }
        String message = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
        return Component.translatable("translator.error.request", message);
    }

    private static String request(String text, String apiUrl, String targetLanguage) {
        try {
            String url = apiUrl
                    + (apiUrl.contains("?") ? "&" : "?")
                    + "text=" + URLEncoder.encode(text, StandardCharsets.UTF_8)
                    + "&target=" + URLEncoder.encode(targetLanguage, StandardCharsets.UTF_8);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .timeout(Duration.ofSeconds(15))
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new TranslationException(Component.translatable("translator.error.http_status", response.statusCode()));
            }

            String body = response.body() == null ? "" : response.body().trim();
            if (body.isEmpty() || looksLikeHtml(body)) {
                throw new TranslationException(Component.translatable("translator.error.html_response"));
            }
            return body;
        } catch (TranslationException e) {
            throw e;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            TranslatorMod.LOGGER.error("Translation request failed", e);
            String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            throw new TranslationException(Component.translatable("translator.error.request", message));
        }
    }

    private static String cacheKey(String text, String apiUrl, String targetLanguage) {
        return apiUrl + "||" + targetLanguage + "||" + text;
    }

    private static boolean looksLikeHtml(String body) {
        String normalized = body.stripLeading().toLowerCase(Locale.ROOT);
        return normalized.startsWith("<!doctype html")
                || normalized.startsWith("<html")
                || normalized.startsWith("<head")
                || normalized.startsWith("<body")
                || normalized.contains("<html");
    }
}
