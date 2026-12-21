package org.telegram.ui;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.util.SparseIntArray;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.Theme;

public final class DGramPalette {
    static final String[] LABELS = {"Основной фон", "Поверхности", "Акцент", "Исходящие сообщения", "Основной текст", "Второстепенный текст","Входящие сообщения","Кнопки","Индикатор папок"};
    private static final String[] KEYS = {"background", "surface", "accent", "bubble", "text", "muted","incoming","buttons","indicator"};
    private static final String[] DEFAULTS = {"#08080A", "#151519", "#FF4081", "#801D49", "#F5F3F5", "#A9A0AA", "#242429", "#FF4081", "#FF4081"};
    private static final String[] BLACK_ROSE = {"#08080B", "#19151B", "#EC86B1", "#F5B8D0", "#F5F5F5", "#A9A0AA","#19151B","#EC86B1","#EC86B1"};
    private DGramPalette() {}
    static String color(int i) { return MessagesController.getGlobalMainSettings().getString("dgram.palette." + KEYS[i], DEFAULTS[i]); }
    static void save(int i, String hex) { MessagesController.getGlobalMainSettings().edit().putString("dgram.palette." + KEYS[i], hex).apply(); }
    static String blackRosePreset() {
        StringBuilder preset = new StringBuilder("DGRAM1");
        for (String color : BLACK_ROSE) preset.append('|').append(color).append("/45/50/100");
        return preset.toString();
    }
    static void reset() {
        SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        for (String key : KEYS) editor.remove("dgram.palette." + key).remove("dgram.style."+key);
        editor.remove("dgram.glassEnabled");
        for(String key:new String[]{"blur","zoom","refraction","stretch","spring","glint","drop","controls"})editor.remove("dgram."+key);
        editor.remove("dgram.rim").remove("dgram.glassOpacity").remove("dgram.glass").remove("dgram.radius").remove("dgram.speed");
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
    public static boolean active(){
        return Theme.getActiveTheme()!=null && "dgram.attheme".equals(Theme.getActiveTheme().assetName);
    }
    public static int glassStrength(){
        return economy() || !MessagesController.getGlobalMainSettings().getBoolean("dgram.glassEnabled",true) || android.os.Build.VERSION.SDK_INT<31 ? 0 : Math.min(100,Math.max(0,setting("glass",38)));
    }
    public static int rimMode(){return Math.max(0,Math.min(2,setting("rim",0)));}
    public static int rim(boolean top){
        if(glassStrength()==0 || rimMode()==2)return 0;
        if(rimMode()==1)return 0x34FFFFFF;
        return top?0x50FFFFFF:0x20FFCADD;
    }
    public static int glassTint(int base){
        int amount=glassStrength();
        int opacity=Math.max(0,Math.min(100,setting("glassOpacity",68)));
        int alpha=amount==0?255:Math.min(249,Math.max(112,124+opacity*131/100-amount*55/100));
        return (base&0xffffff)|(alpha<<24);
    }
    public static int mediaSurface(int fallback, float tint){
        if(Theme.getActiveTheme()==null || !"dgram.attheme".equals(Theme.getActiveTheme().assetName))return fallback;
        int surface=Theme.getColor(Theme.key_windowBackgroundGray)|0xff000000;
        int accent=Theme.getColor(Theme.key_actionBarTabLine)|0xff000000;
        int result=androidx.core.graphics.ColorUtils.blendARGB(surface,accent,tint);
        // White media controls must remain legible with custom light palettes.
        return androidx.core.graphics.ColorUtils.calculateLuminance(result)>.17
            ? androidx.core.graphics.ColorUtils.blendARGB(result,Color.BLACK,.6f):result;
    }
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
        set(colors, 0, Theme.key_player_background,
            Theme.key_actionBarDefaultArchived,
            Theme.key_chats_menuBackground,
            Theme.key_login_progressInner,
            Theme.key_voipgroup_actionBar,
            Theme.key_voipgroup_listViewBackground,
            Theme.key_chat_emojiPanelBackground);
        set(colors, 1, Theme.key_dialogSearchBackground,
            Theme.key_chats_menuTopBackground,
            Theme.key_actionBarDefaultSubmenuBackground,
            Theme.key_chats_archiveBackground,
            Theme.key_chats_archivePullDownBackground,
            Theme.key_voipgroup_dialogBackground,
            Theme.key_player_progressBackground,
            Theme.key_chat_attachPhotoBackground);
        set(colors, 2, Theme.key_login_progressOuter,
            Theme.key_windowBackgroundWhiteBlueText2,
            Theme.key_windowBackgroundWhiteBlueText3,
            Theme.key_windowBackgroundWhiteBlueText4,
            Theme.key_windowBackgroundWhiteBlueText5,
            Theme.key_windowBackgroundWhiteBlueText6,
            Theme.key_windowBackgroundWhiteBlueText7,
            Theme.key_windowBackgroundWhiteBlueIcon,
            Theme.key_windowBackgroundWhiteBlueHeader,
            Theme.key_windowBackgroundWhiteBlueButton,
            Theme.key_player_progress,
            Theme.key_player_buttonActive,
            Theme.key_inappPlayerPlayPause,
            Theme.key_chats_archiveIcon,
            Theme.key_chats_menuItemIcon,
            Theme.key_actionBarDefaultArchivedIcon,
            Theme.key_dialogSearchIcon,
            Theme.key_chat_attachActiveTab,
            Theme.key_checkboxSquareBackground,
            Theme.key_checkbox,
            Theme.key_radioBackgroundChecked,
            Theme.key_windowBackgroundChecked,
            Theme.key_progressCircle,
            Theme.key_chat_inAudioProgress,
            Theme.key_chat_inVoiceSeekbarFill,
            Theme.key_chat_inAudioSeekbarFill,
            Theme.key_chat_inFileProgress,
            Theme.key_chat_inReplyLine,
            Theme.key_chat_inReplyNameText,
            Theme.key_chat_messagePanelSend,
            Theme.key_chat_emojiPanelIconSelected,
            Theme.key_voipgroup_listeningText,
            Theme.key_dialogTextLink,
            Theme.key_dialogTextBlue2,
            Theme.key_dialogTextBlue4);
        set(colors, 4, Theme.key_player_actionBarTitle,
            Theme.key_player_button,
            Theme.key_profile_title,
            Theme.key_chats_nameArchived,
            Theme.key_chats_menuItemText,
            Theme.key_chats_menuName,
            Theme.key_dialogSearchText,
            Theme.key_actionBarDefaultSearch,
            Theme.key_actionBarDefaultArchivedTitle,
            Theme.key_actionBarDefaultArchivedSearch,
            Theme.key_actionBarDefaultSubmenuItem,
            Theme.key_dialogTextBlack,
            Theme.key_voipgroup_nameText,
            Theme.key_voipgroup_actionBarItems);
        set(colors, 5, Theme.key_player_time,
            Theme.key_player_actionBarSubtitle,
            Theme.key_profile_status,
            Theme.key_actionBarDefaultSearchPlaceholder,
            Theme.key_chats_messageArchived,
            Theme.key_chats_menuPhone,
            Theme.key_dialogSearchHint,
            Theme.key_windowBackgroundWhiteHintText,
            Theme.key_dialogTextGray,
            Theme.key_dialogTextGray2,
            Theme.key_dialogTextGray3,
            Theme.key_dialogTextGray4,
            Theme.key_actionBarDefaultSubmenuItemIcon,
            Theme.key_chat_attachUnactiveTab,
            Theme.key_voipgroup_lastSeenText);
        int accent=Color.parseColor(color(2));
        int base=Color.parseColor(color(0));
        int label=RosePage.readable(Color.WHITE,accent);
        colors.put(Theme.key_checkboxSquareCheck,label);
        colors.put(Theme.key_checkboxCheck,label);
        colors.put(Theme.key_listSelector,(accent & 0xffffff)|0x24000000);
        colors.put(Theme.key_actionBarDefaultSelector,(accent & 0xffffff)|0x30000000);
        colors.put(Theme.key_player_progressCachedBackground,androidx.core.graphics.ColorUtils.blendARGB(base,accent,.4f));
        colors.put(Theme.key_chats_actionPressedBackground,androidx.core.graphics.ColorUtils.blendARGB(Color.parseColor(color(7)),base,.12f));
        colors.put(Theme.key_featuredStickers_addButtonPressed,androidx.core.graphics.ColorUtils.blendARGB(accent,base,.12f));
        set(colors,6,Theme.key_chat_inBubble);
        set(colors,7,Theme.key_chats_actionBackground,Theme.key_chat_messagePanelSend);
        set(colors,8,Theme.key_actionBarTabLine,Theme.key_chats_unreadCounter);
        DGramStyle out=style(3);
        int[] stops={Theme.key_chat_outBubbleGradient1,Theme.key_chat_outBubbleGradient2,Theme.key_chat_outBubbleGradient3};
        for(int i=0;i<3;i++)colors.put(stops[i],i+1<out.colors.length?Color.parseColor(out.colors[i+1]):0);
        int foreground = androidx.core.graphics.ColorUtils.calculateLuminance(Color.parseColor(color(7))) > .179 ? Color.BLACK : Color.WHITE;
        colors.put(Theme.key_chats_actionIcon, foreground);
        colors.put(Theme.key_chats_unreadCounterText, RosePage.readable(Color.WHITE,Color.parseColor(color(8))));
        colors.put(Theme.key_featuredStickers_buttonText, label);
        int bubble = Color.parseColor(color(3));
        boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(bubble) > 0.179;
        colors.put(Theme.key_chat_messageTextOut, RosePage.readable(light ? 0xff21151c : Color.WHITE,bubble));
        int secondary=RosePage.readable(light ? 0xff473346 : 0xffffcde2,bubble);
        for(int slot:new int[]{Theme.key_chat_outTimeText,Theme.key_chat_outReplyNameText,
                Theme.key_chat_messageLinkOut,Theme.key_chat_outSentCheck,Theme.key_chat_outSentCheckRead,
                Theme.key_chat_outReplyLine})colors.put(slot,secondary);
        int incoming=Color.parseColor(color(6));
        colors.put(Theme.key_chat_inTimeText,RosePage.readable(Color.parseColor(color(5)),incoming));
        colors.put(Theme.key_chat_messageTextIn,RosePage.readable(Color.parseColor(color(4)),Color.parseColor(color(6))));
        set(colors, 4, Theme.key_windowBackgroundWhiteBlackText, Theme.key_chats_name, Theme.key_actionBarDefaultTitle, Theme.key_dialogTextBlack, Theme.key_chat_messagePanelText);
    }
    private static void set(SparseIntArray colors, int i, int... slots) {
        int value = Color.parseColor(color(i));
        for (int slot : slots) colors.put(slot, value);
    }
}
