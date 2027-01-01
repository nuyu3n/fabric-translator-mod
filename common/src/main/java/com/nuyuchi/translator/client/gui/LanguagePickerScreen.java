package com.nuyuchi.translator.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import com.nuyuchi.translator.client.TranslationLanguages;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * 翻訳先の言語を、名前で検索して選べる画面。一覧に無い言語は言語コードを直接入力して使える。
 */
public class LanguagePickerScreen extends Screen {
    private static final Pattern CUSTOM_CODE = Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,4})?");
    private static final int HEADER_HEIGHT = 12 + 9 + 4 + 15 + 6;

    private final Screen parent;
    private final Consumer<String> onSelected;
    private final String initialCode;

    private HeaderAndFooterLayout layout;
    private EditBox search;
    private LanguageList list;

    public LanguagePickerScreen(Screen parent, String currentCode, Consumer<String> onSelected) {
        super(Component.translatable("screen.translator.language.title"));
        this.parent = parent;
        this.onSelected = onSelected;
        this.initialCode = currentCode == null || currentCode.isBlank() ? TranslationLanguages.AUTO : currentCode;
    }

    @Override
    protected void init() {
        this.layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, 33);

        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(this.title, this.font));
        this.search = header.addChild(new EditBox(this.font, 0, 0, 220, 15, Component.translatable("screen.translator.language.search")));
        this.search.setHint(Component.translatable("screen.translator.language.search").withStyle(EditBox.SEARCH_HINT_STYLE));
        this.search.setResponder(text -> {
            if (this.list != null) {
                this.list.filter(text);
            }
        });

        this.list = this.layout.addToContents(new LanguageList(this.minecraft));

        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(Component.translatable("screen.translator.language.select"), button -> confirm()).width(150).build());
        footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(150).build());

        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
    }

    @Override
    protected void setInitialFocus() {
        if (this.search != null) {
            this.setInitialFocus(this.search);
        } else {
            super.setInitialFocus();
        }
    }

    @Override
    protected void repositionElements() {
        if (this.layout == null) {
            return;
        }
        this.layout.arrangeElements();
        if (this.list != null) {
            this.list.updateSize(this.width, this.layout);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // 検索欄で Enter を押したら、一覧で選ばれているもの（無ければ先頭）で決定
        if (event.isConfirmation() && this.search != null && this.search.isFocused() && this.list != null) {
            if (this.list.getSelected() == null && !this.list.children().isEmpty()) {
                this.list.setSelected(this.list.children().get(0));
            }
            confirm();
            return true;
        }
        return super.keyPressed(event);
    }

    private void confirm() {
        if (this.list != null && this.list.getSelected() != null) {
            this.onSelected.accept(this.list.getSelected().code);
        }
        this.onClose();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        } else {
            super.onClose();
        }
    }

    private class LanguageList extends ObjectSelectionList<LanguageList.Entry> {
        LanguageList(Minecraft minecraft) {
            super(minecraft, LanguagePickerScreen.this.width, LanguagePickerScreen.this.height - HEADER_HEIGHT - 33, HEADER_HEIGHT, 20);
            filter("");
            if (this.getSelected() != null) {
                this.centerScrollOn(this.getSelected());
            }
        }

        void filter(String query) {
            String trimmed = query == null ? "" : query.trim();
            String selectedCode = this.getSelected() != null ? this.getSelected().code : LanguagePickerScreen.this.initialCode;

            List<Entry> entries = new ArrayList<>();
            if (trimmed.isEmpty() || matchesAuto(trimmed)) {
                entries.add(new Entry(TranslationLanguages.AUTO,
                        TranslatorSettingsScreen.describeLanguage(TranslationLanguages.AUTO),
                        Component.translatable("screen.translator.language.auto_description")));
            }

            boolean exactCodeExists = false;
            for (TranslationLanguages.Language lang : TranslationLanguages.ALL) {
                if (lang.code().equalsIgnoreCase(trimmed)) {
                    exactCodeExists = true;
                }
                if (lang.matches(trimmed)) {
                    entries.add(new Entry(lang.code(), Component.literal(lang.nativeName()), Component.literal(lang.englishName())));
                }
            }

            // 一覧に無い言語コードは、そのまま使えるようにする
            if (!exactCodeExists && CUSTOM_CODE.matcher(trimmed).matches()) {
                entries.add(new Entry(trimmed,
                        Component.translatable("screen.translator.language.custom", trimmed),
                        Component.translatable("screen.translator.language.custom_description")));
            }

            this.replaceEntries(entries);
            Entry toSelect = null;
            for (Entry entry : entries) {
                if (entry.code.equalsIgnoreCase(selectedCode)) {
                    toSelect = entry;
                    break;
                }
            }
            this.setSelected(toSelect);
            this.refreshScrollAmount();
        }

        private boolean matchesAuto(String query) {
            String q = query.toLowerCase();
            return "auto".contains(q)
                    || Component.translatable("screen.translator.language.auto").getString().toLowerCase().contains(q);
        }

        @Override
        public int getRowWidth() {
            return 300;
        }

        class Entry extends ObjectSelectionList.Entry<Entry> {
            final String code;
            private final Component name;
            private final Component description;

            Entry(String code, Component name, Component description) {
                this.code = code;
                this.name = name;
                this.description = description;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                var font = LanguagePickerScreen.this.font;
                int x = this.getContentX() + 4;
                int y = this.getContentYMiddle() - 4;
                graphics.text(font, this.name, x, y, 0xFFFFFFFF);

                int nameWidth = font.width(this.name);
                graphics.text(font, Component.empty().append(this.description).withStyle(ChatFormatting.GRAY),
                        x + nameWidth + 8, y, 0xFFA0A0A0);

                if (!this.code.equals(TranslationLanguages.AUTO)) {
                    int codeWidth = font.width(this.code);
                    graphics.text(font, this.code, this.getContentRight() - codeWidth - 4, y, 0xFF808080);
                }
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (event.isSelection()) {
                    LanguageList.this.setSelected(this);
                    LanguagePickerScreen.this.confirm();
                    return true;
                }
                return super.keyPressed(event);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                if (!event.isLeftMouse()) {
                    return false;
                }
                LanguageList.this.setSelected(this);
                if (doubleClick) {
                    LanguagePickerScreen.this.confirm();
                }
                return true;
            }

            @Override
            public Component getNarration() {
                return Component.translatable("narrator.select", this.name);
            }
        }
    }
}
