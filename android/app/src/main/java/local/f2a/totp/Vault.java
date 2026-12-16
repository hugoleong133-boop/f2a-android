package local.f2a.totp;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;

import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * 账号仓库：整份 JSON 用 Android Keystore 里不可导出的 AES 密钥加密后存 SharedPreferences。
 * 等价 iOS 的 ThisDeviceOnly Keychain：allowBackup=false，不进系统备份。
 */
public class Vault {
    private static final String PREFS = "f2a_vault";
    private static final String KEY_ALIAS = "f2a_vault_key";
    private static final String KEY_DATA = "accounts";

    private final Context ctx;

    public Vault(Context c) { this.ctx = c.getApplicationContext(); }

    private SecretKey getKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return (SecretKey) ks.getKey(KEY_ALIAS, null);

        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    public List<Account> load() {
        List<Account> list = new ArrayList<>();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String payload = sp.getString(KEY_DATA, null);
        if (payload == null) return list;
        try {
            String[] parts = payload.split("\\.");
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] ct = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, iv));
            byte[] plain = c.doFinal(ct);
            JSONArray arr = new JSONArray(new String(plain, "UTF-8"));
            for (int i = 0; i < arr.length(); i++) list.add(Account.fromJson(arr.getJSONObject(i)));
        } catch (Exception e) {
            // 解不开就当作空
        }
        return list;
    }

    public void save(List<Account> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Account a : list) arr.put(a.toJson());
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, getKey());
            byte[] iv = c.getIV();
            byte[] ct = c.doFinal(arr.toString().getBytes("UTF-8"));
            String payload = Base64.encodeToString(iv, Base64.NO_WRAP) + "."
                    + Base64.encodeToString(ct, Base64.NO_WRAP);
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_DATA, payload).apply();
        } catch (Exception e) {
            // ignore
        }
    }
}
