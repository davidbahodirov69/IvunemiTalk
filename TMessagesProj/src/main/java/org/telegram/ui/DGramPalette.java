package org.telegram.ui;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.util.SparseIntArray;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.Theme;

public final class DGramPalette {
    static final String[] LABELS = {"Основной фон", "Поверхности", "Акцент", "Исходящие сообщения", "Основной текст"};
    private static final String[] KEYS = {"background", "surface", "accent", "bubble", "text"};
    private static final String[] DEFAULTS = {"#080808", "#181818", "#FF85B3", "#F5B8D0", "#F5F5F5"};
    private DGramPalette() {}
    static String color(int i) { return MessagesController.getGlobalMainSettings().getString("dgram.palette." + KEYS[i], DEFAULTS[i]); }
    static void save(int i, String hex) { MessagesController.getGlobalMainSettings().edit().putString("dgram.palette." + KEYS[i], hex).apply(); }
    public static void apply(SparseIntArray colors) {
        set(colors, 0, Theme.key_windowBackgroundWhite, Theme.key_actionBarDefault, Theme.key_chat_wallpaper);
        set(colors, 1, Theme.key_windowBackgroundGray, Theme.key_chat_inBubble, Theme.key_dialogBackground, Theme.key_chat_messagePanelBackground);
        set(colors, 2, Theme.key_windowBackgroundWhiteLinkText, Theme.key_chat_messageLinkIn, Theme.key_windowBackgroundWhiteBlueText, Theme.key_dialogTextBlue, Theme.key_chats_actionBackground, Theme.key_chat_messagePanelSend, Theme.key_actionBarDefaultIcon, Theme.key_chats_unreadCounter);
        set(colors, 3, Theme.key_chat_outBubble);
        int bubble = Color.parseColor(color(3));
        boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(bubble) > 0.179;
        colors.put(Theme.key_chat_messageTextOut, light ? 0xff21151c : Color.WHITE);
        set(colors, 4, Theme.key_chat_messageTextIn, Theme.key_windowBackgroundWhiteBlackText, Theme.key_chats_name, Theme.key_actionBarDefaultTitle, Theme.key_dialogTextBlack, Theme.key_chat_messagePanelText);
    }
    private static void set(SparseIntArray colors, int i, int... slots) {
        int value = Color.parseColor(color(i));
        for (int slot : slots) colors.put(slot, value);
    }
}
