package org.telegram.ui;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypted local names and membership. The independent suppression list survives key loss. */
final class DGramVaultIndex {
    private final String alias;
    private final SharedPreferences prefs;
    private final SecretKey key;
    final JSONObject names,folders;
    final java.util.ArrayList<String> order=new java.util.ArrayList<>();
    String selected = "*";
    DGramVaultIndex(SharedPreferences prefs,long user) throws Exception {
        if(user==0)throw new IllegalStateException();
        alias="dgram.vault.v1."+user;
        this.prefs=prefs;
        String data=prefs.getString(alias,null);
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if(!ks.containsAlias(alias)){
            if(data!=null)throw new IllegalStateException();
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
            key=generator.generateKey();
        }else key=(SecretKey)ks.getKey(alias,null);
        if(data==null){names=new JSONObject();folders=new JSONObject();return;}
        byte[] bytes=Base64.decode(data,Base64.NO_WRAP);
        if(bytes.length<28)throw new IllegalArgumentException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));
        cipher.updateAAD(alias.getBytes(StandardCharsets.UTF_8));
        JSONObject json=new JSONObject(new String(cipher.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8));
        names=json.getJSONObject("names");folders=json.getJSONObject("folders");
        org.json.JSONArray saved=json.optJSONArray("order");
        if(saved!=null)for(int i=0;i<saved.length();i++){
            String id=saved.optString(i);
            if(names.has(id) && !order.contains(id))order.add(id);
        }
        java.util.Iterator<String> keys=names.keys();
        while(keys.hasNext()){
            String id=keys.next();
            if(!order.contains(id))order.add(id);
        }
        String last=json.optString("selected","*");
        if(last.isEmpty() || names.has(last)) selected=last;
    }
    void save(SharedPreferences.Editor editor)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key);
        cipher.updateAAD(alias.getBytes(StandardCharsets.UTF_8));
        byte[] nonce=cipher.getIV();
        if(nonce.length!=12)throw new IllegalStateException();
        byte[] payload=cipher.doFinal(new JSONObject().put("names",names).put("folders",folders).put("selected",selected).put("order",new org.json.JSONArray(order)).toString().getBytes(StandardCharsets.UTF_8));
        byte[] result=Arrays.copyOf(nonce,nonce.length+payload.length);
        System.arraycopy(payload,0,result,nonce.length,payload.length);
        editor.putString(alias,Base64.encodeToString(result,Base64.NO_WRAP));
    }
}
