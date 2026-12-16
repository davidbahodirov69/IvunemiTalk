#!/usr/bin/env bash
set -euo pipefail
base=TMessagesProj/src/main/java/org/telegram
ui=$base/ui
classes=$(mktemp -d)
javac -d "$classes" "$ui/DGramStyle.java" "$ui/DGramTabOrder.java" Tools/DGram/DGram{Style,TabOrder}Test.java
javac -d "$classes" "$base/messenger/DGramOriginal.java" Tools/DGram/DGramOriginalTest.java
java -cp "$classes" org.telegram.messenger.DGramOriginalTest
java -cp "$classes" org.telegram.ui.DGramStyleTest
java -cp "$classes" org.telegram.ui.DGramTabOrderTest
grep -Fq 'private static final String BASE = "";' "$ui/DGramUpdates.java"
grep -Fq 'SUPPORTS_PASSKEYS = false' "$base/messenger/BuildVars.java"
grep -Fq 'LOGS_ENABLED = DEBUG_PRIVATE_VERSION &&' "$base/messenger/BuildVars.java"
grep -Fq 'DGramVaultActivity.hidden' "$base/messenger/NotificationsController.java"
grep -Fq 'DGramVaultActivity.hiddenResult' "$ui/Adapters/DialogsSearchAdapter.java"
grep -Fq 'DGramVaultActivity.hidden' "$ui/ChatActivity.java"
grep -Fq 'AndroidKeyStore' "$ui/DGramVaultIndex.java"
grep -Fq 'AES/GCM/NoPadding' "$ui/DGramVaultIndex.java"
if grep -Eq 'downloadModelIfNeeded|URLConnection|HttpClient|sendMessage\(|FileLog\.' "$ui/DGramIncoming.java"; then exit 1; fi
if grep -Eq 'FileLog\.|android\.util\.Log\.' "$ui"/DGram{Incoming,VaultIndex,VaultActivity,Chat,Studio}.java; then exit 1; fi
test "$(git hash-object Tools/DGram/original.png)" = "6fa33d93c90b2a92ce62d8d5668b97554f3ef4b4"
grep -Fq 'getBoolean("dgram.originalPhotos", true)' "$ui/DGramSettingsActivity.java"
grep -Fq 'dgramPreview(document,f)' "$base/messenger/SendMessagesHelper.java"
grep -Fq 'final String pathFinal = path;' "$base/messenger/SendMessagesHelper.java"
grep -Fq 'bindDGramOriginal(messageObject,cacheType,false)' "$ui/Cells/ChatMessageCell.java"
grep -Fq 'dgramDisplayGroup(message)' "$ui/ChatActivity.java"
grep -Fq 'openingObject.isDGramOriginal()' "$ui/PhotoViewer.java"
echo "DGram source guards passed"
