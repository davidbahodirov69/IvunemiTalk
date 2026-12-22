// Static source checks only. Run from the repository root with Node 18+.
'use strict';
const fs = require('node:fs');
const assert = require('node:assert/strict');
const root = 'TMessagesProj/src/main/java/org/telegram/';
const cache = new Map();
function read(name) {
    if (!cache.has(name)) {
        const path = root + name + '.java';
        cache.set(name, fs.readFileSync(path, 'utf8'));
    }
    return cache.get(name);
}
let count=0;
function has(name,...snippets){
    for(const snippet of snippets){
        assert.ok(read(name).includes(snippet),name+' missing '+snippet);
        count++;
    }
}
function excludes(name,pattern){
    assert.doesNotMatch(read(name),pattern);
    count++;
}
has('ui/DGramPalette','"#08080A"', '"#151519"', '"#FF4081"', 'BLACK_ROSE', 'VERSION.SDK_INT<31','glassOpacity','glassStrength()');
has('ui/MainTabsActivity','createTabSource(false)','createTabSource(true)','tabsView.skipBackdropCapture()','DGramFolders.unmutedBadge');
has('ui/MainTabsLayout','liquid.follow(','roseDragging=true','MotionEvent.ACTION_CANCEL','SharedConfig.animationsEnabled()','selectedTabPositionX.cancel()');
has('ui/DGramLiquidBar','new SpringAnimation','getDrawable(0)','Build.VERSION.SDK_INT>=33','isHardwareAccelerated()', 'isPowerSaveMode()', 'node.discardDisplayList()', 'createRuntimeShaderEffect','if(flat)');
has('ui/DGramGlassControls','style(Switch widget','style(SeekBar bar','ClipDrawable.HORIZONTAL','setMinimumHeight');
for(const key of ['refraction','zoom','blur','glint','drop','stretch','spring']){
    has('ui/DGramStudio','"'+key+'"');
    has('ui/DGramLiquidBar','"'+key+'"');
}
excludes('ui/DGramLiquidBar',/WebView|Bitmap\.createBitmap|PixelCopy/);
excludes('ui/DGramGlassControls',/WebView/);
has('ui/ChatActivity','DGramPalette.glassTint(', 'dgramAuthorizedDialog != requestedDialog', 'roseChat.gestures()', 'dgramGesture("swipe",true)');
has('ui/DGramStudio','DGramPalette.blackRosePreset()','movePoint(-1)','removePoint()', 'redrawSamples()');
has('ui/DGramSettingsActivity','filterSettings()','"compactBot"','"hideKeyboardOnScroll"');
assert.equal((read('ui/DGramSettingsActivity').match(/=section\("/g)||[]).length,10); count++;
has('ui/Components/ChatActivityEnterView','DGramSettingsActivity.compactBotMenu()');
has('ui/DialogsActivity','DGramVaultActivity.enter(DialogsActivity.this,picked)','DGramVaultActivity.hideIcon()', 'isVisible && !dgramHome()');
has('ui/LaunchActivity','resumeVaultGuard();','LayoutParams.FLAG_SECURE','SystemClock.elapsedRealtime()>=vaultDeadline','vaultPausedAccount!=UserConfig.selectedAccount');
has('ui/DGramVaultActivity','getInt("dgram.vault.background",0)','setBackgroundDelay(delays[i])');
has('ui/DGramVaultIndex','AndroidKeyStore','AES/GCM/NoPadding','json.optJSONArray("order")','json.optString("selected","*")');
has('ui/DGramVaultActivity','FlagSecureReason','BIOMETRIC_STRONG','SharedConfig.isWaitingForPasscodeEnter','search.setSaveEnabled(false)','index.order.remove(id)','index.save(editor)','updateBadge()');
has('ui/Components/ShareAlert','DGramVaultActivity.hidden(currentAccount,selectedDialogs.keyAt(i))');
has('messenger/NotificationsController','new VisiblePushes()','parseStoryPushes(storyPushMessages, names, avatars)','privateFolders && !controller.showBadgeMuted');
has('messenger/ContactsWidgetService','DGramVaultActivity.hidden(accountInstance.getCurrentAccount(),dids.get(num))');
has('messenger/ChatsWidgetService','DGramVaultActivity.hidden(accountInstance.getCurrentAccount(),id)');
has('ui/DGramIncoming','m.isSponsored()','m.isSecret()','m.messageOwner.noforwards','m.messageOwner.ttl','TL_messageEntitySpoiler','offerPackages(token,source)','if(success)start()');
has('ui/DGramLanguages','TranslateLanguage.getAllLanguages()','requireWifi()','downloadPair','!languages.contains("uz")');
has('ui/DGramChat','page.isPeerNoForwards()','TextUtils.equals(original,field.getFieldText())','Вставить в черновик','ownerUser');
for(const name of ['ui/DGramIncoming','ui/DGramFilters','ui/DGramChat','ui/DGramVaultActivity','ui/DGramVaultIndex']){
    excludes(name,/\bsendMessage\(|URLConnection|HttpClient|FileLog\.|android\.util\.Log\./);
}
has('ui/DGramMedia','P640','FPS_60','4_000_000','rememberCamera()','seekMillis()');
has('ui/PhotoViewer','DGramMedia.seekMillis()','DGramMedia.bitrate(');
has('ui/Components/InstantCameraView2','DGramMedia.initialCamera()', 'DGramMedia.rememberCamera()');
has('utils/recorder/audio/AudioCapture','PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED','openMicrophone(MediaRecorder.AudioSource.DEFAULT','if(!ready)recorder.release()');
has('ui/DGramSettingsActivity','"iconsOnly"','"hidePhoneNumber"','"commaMention"','"hideTitleStatus"','"greetings"','"showIdAndDc"','"dividers"');
has('ui/Components/glass/GlassTabView','setIconsOnly(boolean enabled)','enabled ? INVISIBLE : VISIBLE');
has('ui/MainTabsActivity','setIconsOnly(iconsOnly)','setContentDescription(DGramNavigation.name(id))');
has('ui/SettingsActivity','user.id == getUserConfig().getClientUserId() && DGramSettingsActivity.flag("hidePhoneNumber"');
has('ui/ProfileActivity','userId == getUserConfig().getClientUserId() && DGramSettingsActivity.flag("hidePhoneNumber"','peerChat.photo.dc_id','peerUser.photo.dc_id');
has('ui/DialogsActivity','hideTitleStatus ? null','!hideTitleStatus && user != null');
has('ui/Components/ChatGreetingsView','preview || org.telegram.ui.DGramSettingsActivity.flag("greetings"');
has('ui/RosePage','flag("dividers",true)');
has('ui/ChatActivity','start == 0 && !user.bot','name + mentionEnd','0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE','roseChat.calculate(chatActivityEnterView)');
has('ui/DGramChat','DGramCalculator.convert(original,index)','!plain(field.getFieldText())','!TextUtils.equals(original,field.getFieldText())','field.setFieldText(result)');
has('ui/DGramCalculator','depth > 16','draft.length() > 160','parser.pos != s.length()','utc.setLenient(false)','MathContext.DECIMAL128');
excludes('ui/DGramCalculator',/android\.|ScriptEngine|java\.net|sendMessage\(/);
has('ui/DGramVaultActivity','d.unread_count>0 || d.unread_mark','Collections.sort(matches','item.addView(badge,1,lp)');
has('ui/DGramLiquidBar','lightTransform.setTranslate','rim.getShader().setLocalMatrix(lightTransform)');
has('ui/DGramMedia','choice("screenTone",TONE)','choice("screenLight",LIGHT)','flag("holdZoom",false)');
has('ui/Components/InstantCameraView2','DGramMedia.screenTone()','DGramMedia.screenLight()','attributes.screenBrightness = previousWindowBrightness','if (!holdZoom) animateZoomReset()','pinchOrigin = holdZoom ? zoomProgress : 0f');
has('ui/PhotoViewer','!allowLoopingOnPause() && DGramSettingsActivity.flag("pauseVideo", false)','DGramSettingsActivity.flag("volumeKeys", true)');
has('ui/Cells/ChatMessageCell','roseHideReactions(messageObject)','"hidePrivate"','"hideChannel" : "hideGroup"','"smallSticker"','"noShare"','"editPen"','getFormatterDayWithSeconds()');
has('ui/Components/ChatActivityEnterView','flag("literal", false)');
has('messenger/LocaleController','flag("exactNumbers", false)','rounded[0] = number');
has('messenger/NotificationsController','flag("noDelay", false)');
has('ui/ActionBar/ActionBar','roseEvent()','roseFireworks.onDraw','roseSnow.onDraw','DGramPalette.economy()');
has('ui/Cells/DialogCell','limitPreviewMarks(messageStringFinal)','++count > 4');
has('ui/ChatActivity','isTopic ? "nextTopic" : "nextChannel"','"topicPanel"','"wideChannel"','roseChooseExport()','snapshot.equals(roseSelection())','m.isSecretMedia()','m.messageOwner.ttl_period>0','selectedMessagesCanCopyIds[0].get(m.getId())','m.isEphemeral()','m.deleted','m.messageOwner.noforwards','Intent.ACTION_CREATE_DOCUMENT','openOutputStream(uri,"wt")');
has('messenger/MessageObject','flag("wideChannel", false)','!channel.megagroup');
has('ui/DGramNavigation','ICONS.length','dgram.tabs.icon.','editIcon(id)');
has('ui/MainTabsActivity','setTabAnimation(DGramNavigation.icon(id))');
has('ui/Components/AudioPlayerAlert','updateArtColor(b)','Bitmap.Config.HARDWARE','"musicDots"','isMessagePaused()','"roundArtwork"');
has('ui/DGramSettingsActivity','toggleForceDisableTabletMode()','"EnableInAppVibrate"','"dgram.seenRevision"','"markNew"');
has('ui/DGramSettingsActivity','getGlobalNotificationsSettings()','push.edit().putBoolean("pushService",!keep)','ApplicationLoader.startPushService()','finishAndRemoveTask()','new ProxyListActivity()');
excludes('ui/DGramSettingsActivity',/killProcess\(|System\.exit\(/);
console.log(count+' source assertions passed across '+cache.size+' files. No Android runtime coverage.');
