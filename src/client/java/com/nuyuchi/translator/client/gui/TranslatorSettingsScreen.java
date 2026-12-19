package com.nuyuchi.translator.client.gui;

import com.nuyuchi.translator.TranslatorModClient;
import com.nuyuchi.translator.client.TooltipTranslator;
import com.nuyuchi.translator.client.TranslationLanguages;
import com.nuyuchi.translator.client.TranslationService;
import com.nuyuchi.translator.client.TranslatorConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 翻訳MODの設定画面。変更は「完了」を押すまで保存されない。
 */
public class TranslatorSettingsScreen extends Screen {
    private static final int CONTENT_WIDTH = 310;
    private static final int HALF_WIDTH = (CONTENT_WIDTH - 10) / 2;
    private static final String TEST_TEXT = "Hello! Thank you for playing.";

    private final Screen previousScreen;
    private HeaderAndFooterLayout layout;

    // 編集中の値（言語選択画面との行き来で init() が呼び直されても保つ）
    private String editingUrl;
    private String editingLanguage;
    private boolean editingChatButton;
    private boolean editingTooltipHint;

    private Component urlStatus = Component.empty();
    private Component testStatus = Component.empty();
    private boolean testRunning = false;

    private StringWidget urlStatusWidget;
    private StringWidget testStatusWidget;
    private Button testButton;
    private Button languageButton;

    public TranslatorSettingsScreen(Screen previousScreen) {
        super(Component.translatable("screen.translator.settings.title"));
        this.previousScreen = previousScreen;
        this.editingUrl = TranslatorConfig.getApiUrl();
        this.editingLanguage = TranslatorConfig.getTargetLanguage();
        this.editingChatButton = TranslatorConfig.isChatButtonEnabled();
        this.editingTooltipHint = TranslatorConfig.isTooltipHintEnabled();
    }

    @Override
    protected void init() {
        this.layout = new HeaderAndFooterLayout(this, 33, 33);
        this.layout.addTitleHeader(this.title, this.font);

        LinearLayout content = this.layout.addToContents(LinearLayout.vertical().spacing(4));
        content.defaultCellSetting().alignHorizontallyLeft();

        // --- 翻訳 API ---
        content.addChild(sectionLabel("screen.translator.settings.api_url"));
        EditBox urlBox = new EditBox(this.font, CONTENT_WIDTH, 20, Component.translatable("screen.translator.settings.api_url"));
        urlBox.setMaxLength(4096);
        urlBox.setValue(this.editingUrl == null || this.editingUrl.equals(TranslatorConfig.PLACEHOLDER_URL) ? "" : this.editingUrl);
        urlBox.setHint(Component.translatable("screen.translator.settings.api_url_hint").withStyle(EditBox.DEFAULT_HINT_STYLE));
        urlBox.setResponder(value -> {
            if (!value.equals(this.editingUrl)) {
                setTestStatus(Component.empty());
            }
            this.editingUrl = value;
            updateUrlStatus();
        });
        content.addChild(urlBox);

        this.urlStatusWidget = content.addChild(new StringWidget(CONTENT_WIDTH, 9, Component.empty(), this.font));
        updateUrlStatus();

        // --- 翻訳先の言語 ---
        content.addChild(sectionLabel("screen.translator.settings.target_language"), s -> s.paddingTop(6));
        this.languageButton = content.addChild(Button.builder(languageButtonLabel(), button -> openLanguagePicker())
                .width(CONTENT_WIDTH)
                .tooltip(Tooltip.create(Component.translatable("screen.translator.settings.target_language.tooltip")))
                .build());

        // --- 表示 ---
        content.addChild(sectionLabel("screen.translator.settings.display"), s -> s.paddingTop(6));
        LinearLayout toggles = content.addChild(LinearLayout.horizontal().spacing(10));
        CycleButton<Boolean> chatToggle = CycleButton.onOffBuilder(this.editingChatButton)
                .create(0, 0, HALF_WIDTH, 20, Component.translatable("screen.translator.settings.chat_button"),
                        (button, value) -> this.editingChatButton = value);
        chatToggle.setTooltip(Tooltip.create(Component.translatable("screen.translator.settings.chat_button.tooltip")));
        toggles.addChild(chatToggle);

        CycleButton<Boolean> hintToggle = CycleButton.onOffBuilder(this.editingTooltipHint)
                .create(0, 0, HALF_WIDTH, 20, Component.translatable("screen.translator.settings.tooltip_hint"),
                        (button, value) -> this.editingTooltipHint = value);
        hintToggle.setTooltip(Tooltip.create(Component.translatable("screen.translator.settings.tooltip_hint.tooltip")));
        toggles.addChild(hintToggle);

        // --- 接続テスト ---
        LinearLayout testRow = content.addChild(LinearLayout.horizontal().spacing(10), s -> s.paddingTop(6));
        this.testButton = testRow.addChild(Button.builder(Component.translatable("screen.translator.settings.test"), button -> runTest())
                .width(100)
                .tooltip(Tooltip.create(Component.translatable("screen.translator.settings.test.tooltip")))
                .build());
        this.testStatusWidget = testRow.addChild(new StringWidget(CONTENT_WIDTH - 110, 20, this.testStatus, this.font));
        this.testButton.active = !this.testRunning;

        // --- フッター ---
        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> saveAndClose()).width(100).build());
        footer.addChild(Button.builder(Component.translatable("screen.translator.settings.reset"), button -> resetToDefaults())
                .width(100)
                .tooltip(Tooltip.create(Component.translatable("screen.translator.settings.reset.tooltip")))
                .build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(100).build());

        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
    }

    @Override
    protected void repositionElements() {
        if (this.layout != null) {
            this.layout.arrangeElements();
        }
    }

    private StringWidget sectionLabel(String key) {
        return new StringWidget(CONTENT_WIDTH, 9, Component.translatable(key).withStyle(ChatFormatting.GRAY), this.font);
    }

    private Component languageButtonLabel() {
        return describeLanguage(this.editingLanguage);
    }

    /** 言語コードを「日本語 (ja)」のような表示名にする。 */
    public static Component describeLanguage(String code) {
        if (code == null || code.isBlank() || code.equalsIgnoreCase(TranslationLanguages.AUTO)) {
            String resolved = TranslatorConfig.resolve(TranslationLanguages.AUTO);
            TranslationLanguages.Language lang = TranslationLanguages.find(resolved);
            String name = lang != null ? lang.nativeName() : resolved;
            return Component.translatable("screen.translator.language.auto_with_current", name);
        }
        TranslationLanguages.Language lang = TranslationLanguages.find(code);
        if (lang != null) {
            return Component.literal(lang.nativeName() + " (" + lang.code() + ")");
        }
        return Component.translatable("screen.translator.language.custom_value", code);
    }

    private void updateUrlStatus() {
        String url = this.editingUrl == null ? "" : this.editingUrl.trim();
        MutableComponent status;
        if (url.isEmpty() || url.equals(TranslatorConfig.PLACEHOLDER_URL)) {
            status = Component.translatable("screen.translator.settings.url_status.empty").withStyle(ChatFormatting.YELLOW);
        } else if (!TranslatorConfig.isUsableUrl(url)) {
            status = Component.translatable("screen.translator.settings.url_status.invalid").withStyle(ChatFormatting.RED);
        } else if (!url.contains("script.google.com")) {
            status = Component.translatable("screen.translator.settings.url_status.not_gas").withStyle(ChatFormatting.GOLD);
        } else {
            status = Component.translatable("screen.translator.settings.url_status.ok").withStyle(ChatFormatting.GREEN);
        }
        this.urlStatus = status;
        if (this.urlStatusWidget != null) {
            this.urlStatusWidget.setMessage(status);
        }
    }

    private void openLanguagePicker() {
        if (this.minecraft == null) {
            return;
        }
        this.minecraft.gui.setScreen(new LanguagePickerScreen(this, this.editingLanguage, selected -> {
            if (!selected.equals(this.editingLanguage)) {
                setTestStatus(Component.empty());
            }
            this.editingLanguage = selected;
            if (this.languageButton != null) {
                this.languageButton.setMessage(languageButtonLabel());
            }
        }));
    }

    private void runTest() {
        if (this.testRunning) {
            return;
        }
        String url = this.editingUrl == null ? "" : this.editingUrl.trim();
        String language = TranslatorConfig.resolve(this.editingLanguage);

        this.testRunning = true;
        this.testButton.active = false;
        setTestStatus(Component.translatable("screen.translator.settings.test.running").withStyle(ChatFormatting.GRAY));

        TranslationService.translate(TEST_TEXT, url, language).whenComplete((result, error) -> {
            if (this.minecraft == null) {
                return;
            }
            this.minecraft.execute(() -> {
                this.testRunning = false;
                if (this.testButton != null) {
                    this.testButton.active = true;
                }
                if (error != null) {
                    setTestStatus(Component.empty().withStyle(ChatFormatting.RED)
                            .append(Component.literal(stripFormatting(TranslationService.describeError(error).getString()))));
                } else {
                    setTestStatus(Component.translatable("screen.translator.settings.test.success", result)
                            .withStyle(ChatFormatting.GREEN));
                }
            });
        });
    }

    private void setTestStatus(Component status) {
        this.testStatus = status;
        if (this.testStatusWidget != null) {
            this.testStatusWidget.setMessage(status);
            this.testStatusWidget.setTooltip(status.getString().isEmpty() ? null : Tooltip.create(status));
        }
    }

    private static String stripFormatting(String text) {
        return text.replaceAll("§.", "");
    }

    private void resetToDefaults() {
        this.editingUrl = TranslatorConfig.PLACEHOLDER_URL;
        this.editingLanguage = TranslationLanguages.AUTO;
        this.editingChatButton = true;
        this.editingTooltipHint = true;
        this.testStatus = Component.empty();
        this.rebuildWidgets();
    }

    private void saveAndClose() {
        String url = this.editingUrl == null || this.editingUrl.isBlank() ? TranslatorConfig.PLACEHOLDER_URL : this.editingUrl;
        TranslatorConfig.save(url, this.editingLanguage, this.editingChatButton, this.editingTooltipHint);
        TooltipTranslator.reset();
        TranslatorModClient.showInfoMessage(Component.translatable("screen.translator.settings.saved"));
        this.onClose();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.previousScreen);
        } else {
            super.onClose();
        }
    }
}
