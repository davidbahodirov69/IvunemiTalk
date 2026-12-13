package org.telegram.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class DGramVaultActivity extends UniversalFragment {
    private final ArrayList<Long> shown = new ArrayList<>();
    private static String key(int account) { return "dgram.hidden." + UserConfig.getInstance(account).getClientUserId(); }
    private static Set<String> ids(int account) {
        return MessagesController.getMainSettings(account).getStringSet(key(account), Collections.emptySet());
    }
    public static boolean hasHidden(int account) { return !ids(account).isEmpty(); }
    public static boolean hidden(int account, long did) { return did != 0 && ids(account).contains(Long.toString(did)); }
    public static boolean hiddenResult(int account, Object item) {
        if (item instanceof MessageObject) return hidden(account, ((MessageObject) item).getDialogId());
        if (item instanceof TLRPC.EncryptedChat) return hidden(account, DialogObject.makeEncryptedDialogId(((TLRPC.EncryptedChat) item).id));
        return item instanceof TLObject && hidden(account, DialogObject.getDialogId((TLObject) item));
    }
    public static ArrayList<TLRPC.Dialog> visible(int account, ArrayList<TLRPC.Dialog> source) {
        Set<String> hidden = ids(account);
        if (source == null || hidden.isEmpty()) return source;
        ArrayList<TLRPC.Dialog> visible = new ArrayList<>(source.size());
        for (TLRPC.Dialog dialog : source) if (!hidden.contains(Long.toString(dialog.id))) visible.add(dialog);
        return visible;
    }
    private String title(long id) {
        long peer = id;
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat chat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(id));
            if (chat != null) peer = chat.user_id;
        }
        TLObject obj = getMessagesController().getUserOrChat(peer);
        return obj == null ? Long.toString(id) : DialogObject.getDialogTitle(obj);
    }
    @Override protected CharSequence getTitle() { return "Скрытые чаты"; }
    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        shown.clear();
        items.add(UItem.asButton(-10, "Скрыть чат"));
        for (String value : ids(currentAccount)) {
            long id = Long.parseLong(value);
            items.add(UItem.asButton(shown.size() + 1, title(id)));
            shown.add(id);
        }
    }
    private void setHidden(long id, boolean hide) {
        Set<String> copy = new HashSet<>(ids(currentAccount));
        if (hide) copy.add(Long.toString(id)); else copy.remove(Long.toString(id));
        MessagesController.getMainSettings(currentAccount).edit().putStringSet(key(currentAccount), copy).apply();
        if (hide) NotificationsController.getInstance(currentAccount).removeNotificationsForDialog(id);
        android.content.Context context = getParentActivity();
        android.appwidget.AppWidgetManager manager = android.appwidget.AppWidgetManager.getInstance(context);
        for (Class<?> provider : new Class<?>[]{org.telegram.messenger.ChatsWidgetProvider.class, org.telegram.messenger.ContactsWidgetProvider.class, org.telegram.messenger.FeedWidgetProvider.class}) {
            int[] widgets = manager.getAppWidgetIds(new android.content.ComponentName(context, provider));
            manager.notifyAppWidgetViewDataChanged(widgets, org.telegram.messenger.R.id.list_view);
        }
        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        listView.adapter.update(false);
    }
    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == -10) {
            ArrayList<Long> choices = new ArrayList<>();
            ArrayList<String> names = new ArrayList<>();
            for (TLRPC.Dialog d : getMessagesController().getAllDialogs()) {
                if (d.id == 0 || DialogObject.isFolderDialogId(d.id) || hidden(currentAccount, d.id)) continue;
                choices.add(d.id);
                names.add(title(d.id));
            }
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Выбери чат").setItems(names.toArray(new String[0]), (dialog, i) -> setHidden(choices.get(i), true)).create());
        } else if (item.id > 0 && item.id <= shown.size()) {
            long did = shown.get(item.id - 1);
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(title(did)).setItems(new String[]{"Открыть", "Вернуть в список чатов"}, (dialog, i) -> {
                if (i == 1) { setHidden(did, false); return; }
                Bundle args = new Bundle();
                if (DialogObject.isEncryptedDialog(did)) args.putInt("enc_id", DialogObject.getEncryptedChatId(did));
                else if (did > 0) args.putLong("user_id", did);
                else args.putLong("chat_id", -did);
                ChatActivity chat = new ChatActivity(args);
                chat.dgramAuthorizedDialog = did;
                presentFragment(chat);
            }).create());
        }
    }
    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) { return false; }
}
