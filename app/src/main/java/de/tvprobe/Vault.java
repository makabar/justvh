package de.tvprobe;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

final class Vault {
    static final String KEY="tvh-connection-v1";
    static synchronized SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if(ks.containsAlias(KEY))return (SecretKey)ks.getKey(KEY,null);
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static JSONObject load(SharedPreferences prefs) throws Exception {
        return load(prefs,"connection");
    }
    static JSONObject load(SharedPreferences prefs,String entry) throws Exception {
        String s=prefs.getString(entry,null);
        if(s==null)return null;
        String[] parts=s.split(":");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        return new JSONObject(new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),"UTF-8"));
    }
    static void store(SharedPreferences prefs,JSONObject data) throws Exception {
        store(prefs.edit(),data);
    }
    static void store(SharedPreferences.Editor editor,JSONObject data) throws Exception {
        store(editor,data,"connection");
    }
    static void store(SharedPreferences.Editor editor,JSONObject data,String entry) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key());
        String s=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(data.toString().getBytes("UTF-8")),Base64.NO_WRAP);
        if(!editor.putString(entry,s).commit())throw new java.io.IOException();
    }
}
