package org.telegram.ui;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.util.SparseIntArray;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.Theme;

public final class DGramPalette {
    static final String[] LABELS = {"Основной фон", "Поверхности", "Акцент", "Исходящие сообщения", "Основной текст", "Второстепенный текст","Входящие сообщения","Кнопки","Индикатор папок"};
    private static final String[] KEYS = {"background", "surface", "accent", "bubble", "text", "muted","incoming","buttons","indicator"};
    private static final String[] DEFAULTS = {"#08080B", "#19151B", "#EC86B1", "#F5B8D0", "#F5F5F5", "#A9A0AA","#19151B","#EC86B1","#EC86B1"};
    private DGramPalette() {}
    static String color(int i) { return MessagesController.getGlobalMainSettings().getString("dgram.palette." + KEYS[i], DEFAULTS[i]); }
    static void save(int i, String hex) { MessagesController.getGlobalMainSettings().edit().putString("dgram.palette." + KEYS[i], hex).apply(); }
    static void reset() {
        SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        for (String key : KEYS) editor.remove("dgram.palette." + key).remove("dgram.style."+key);
        editor.remove("dgram.glass").remove("dgram.radius").remove("dgram.speed");
        editor.apply();
    }
    static DGramStyle style(int i){
        String value=MessagesController.getGlobalMainSettings().getString("dgram.style."+KEYS[i],null);
        return new DGramStyle(value==null?color(i)+"/45/50/100":value);
    }
    static DGramStyle original(int i){return new DGramStyle(DEFAULTS[i]+"/45/50/100");}
    static void store(SharedPreferences.Editor e,int i,DGramStyle style){
        e.putString("dgram.palette."+KEYS[i],style.colors[0]).putString("dgram.style."+KEYS[i],style.toString());
    }
    static int setting(String name,int fallback){return MessagesController.getGlobalMainSettings().getInt("dgram."+name,fallback);}
    public static boolean economy(){return MessagesController.getGlobalMainSettings().getBoolean("dgram.economy",false);}
    public static void apply(SparseIntArray colors) {
        set(colors, 0, Theme.key_windowBackgroundWhite, Theme.key_actionBarDefault, Theme.key_chat_wallpaper);
        set(colors, 1, Theme.key_windowBackgroundGray, Theme.key_chat_inBubble, Theme.key_dialogBackground, Theme.key_chat_messagePanelBackground);
        set(colors, 2, Theme.key_windowBackgroundWhiteLinkText, Theme.key_chat_messageLinkIn, Theme.key_windowBackgroundWhiteBlueText, Theme.key_dialogTextBlue, Theme.key_chats_actionBackground, Theme.key_chat_messagePanelSend, Theme.key_actionBarDefaultIcon, Theme.key_chats_unreadCounter);
        set(colors, 3, Theme.key_chat_outBubble);
        set(colors, 5, Theme.key_chats_message, Theme.key_chats_date, Theme.key_windowBackgroundWhiteGrayText, Theme.key_actionBarDefaultSubtitle);
        set(colors, 2, Theme.key_dialogButton, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhiteValueText, Theme.key_featuredStickers_addButton);
        set(colors, 2, Theme.key_glass_tabSelected, Theme.key_glass_tabSelectedText, Theme.key_actionBarTabLine,
            Theme.key_chat_messagePanelIcons, Theme.key_chats_tabUnreadUnactiveBackground, Theme.key_glass_defaultIcon);
        set(colors, 4, Theme.key_glass_tabUnselected);
        set(colors, 5, Theme.key_chat_messagePanelHint);
        set(colors, 1, Theme.key_chats_tabUnreadActiveBackground);
        set(colors,6,Theme.key_chat_inBubble);
        set(colors,7,Theme.key_chats_actionBackground,Theme.key_chat_messagePanelSend);
        set(colors,8,Theme.key_actionBarTabLine,Theme.key_chats_unreadCounter);
        DGramStyle out=style(3);
        int[] stops={Theme.key_chat_outBubbleGradient1,Theme.key_chat_outBubbleGradient2,Theme.key_chat_outBubbleGradient3};
        for(int i=0;i<3;i++)colors.put(stops[i],i+1<out.colors.length?Color.parseColor(out.colors[i+1]):0);
        int foreground = androidx.core.graphics.ColorUtils.calculateLuminance(Color.parseColor(color(7))) > .179 ? Color.BLACK : Color.WHITE;
        colors.put(Theme.key_chats_actionIcon, foreground);
        colors.put(Theme.key_chats_unreadCounterText, RosePage.readable(Color.WHITE,Color.parseColor(color(8))));
        colors.put(Theme.key_featuredStickers_buttonText, foreground);
        int bubble = Color.parseColor(color(3));
        boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(bubble) > 0.179;
        colors.put(Theme.key_chat_messageTextOut, light ? 0xff21151c : Color.WHITE);
        colors.put(Theme.key_chat_messageTextIn,RosePage.readable(Color.parseColor(color(4)),Color.parseColor(color(6))));
        set(colors, 4, Theme.key_windowBackgroundWhiteBlackText, Theme.key_chats_name, Theme.key_actionBarDefaultTitle, Theme.key_dialogTextBlack, Theme.key_chat_messagePanelText);
    }
    private static void set(SparseIntArray colors, int i, int... slots) {
        int value = Color.parseColor(color(i));
        for (int slot : slots) colors.put(slot, value);
    }
}
