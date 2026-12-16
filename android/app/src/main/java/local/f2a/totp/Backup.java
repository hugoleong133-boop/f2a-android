package local.f2a.totp;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 跨端加密备份，与 iOS 版同一格式（可互相导入）：
 *   JSON {format:"f2a-backup",version:1,kdf:"PBKDF2-HMAC-SHA256",iterations:100000,
 *         salt:base64, cipher:"AES-256-GCM", payload:base64(nonce12||ct||tag16), createdAt}
 * 密钥 = PBKDF2-HMAC-SHA256(password, salt, 100000, 32)
 */
public class Backup {
    private static final int ITERATIONS = 100000;
    private static final int KEY_LEN = 32;

    public static String exportBackup(List<Account> accounts, String password) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] key = pbkdf2(password, salt, ITERATIONS, KEY_LEN);

        JSONArray arr = new JSONArray();
        for (Account a : accounts) arr.put(a.toJson());
        byte[] plain = arr.toString().getBytes(StandardCharsets.UTF_8);

        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(nonce);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] ct = c.doFinal(plain);

        byte[] combined = new byte[nonce.length + ct.length];
        System.arraycopy(nonce, 0, combined, 0, nonce.length);
        System.arraycopy(ct, 0, combined, nonce.length, ct.length);

        JSONObject o = new JSONObject();
        o.put("format", "f2a-backup");
        o.put("version", 1);
        o.put("kdf", "PBKDF2-HMAC-SHA256");
        o.put("iterations", ITERATIONS);
        o.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        o.put("cipher", "AES-256-GCM");
        o.put("payload", Base64.encodeToString(combined, Base64.NO_WRAP));
        o.put("createdAt", nowIso());
        return o.toString();
    }

    public static List<Account> importBackup(String json, String password) throws Exception {
        JSONObject o = new JSONObject(json);
        if (!"f2a-backup".equals(o.optString("format"))) throw new Exception("bad format");
        int iters = o.optInt("iterations", ITERATIONS);
        byte[] salt = Base64.decode(o.getString("salt"), Base64.NO_WRAP);
        byte[] combined = Base64.decode(o.getString("payload"), Base64.NO_WRAP);
        byte[] key = pbkdf2(password, salt, iters, KEY_LEN);

        byte[] nonce = new byte[12];
        System.arraycopy(combined, 0, nonce, 0, 12);
        byte[] ct = new byte[combined.length - 12];
        System.arraycopy(combined, 12, ct, 0, ct.length);

        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] plain = c.doFinal(ct);

        JSONArray arr = new JSONArray(new String(plain, StandardCharsets.UTF_8));
        List<Account> list = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) list.add(Account.fromJson(arr.getJSONObject(i)));
        return list;
    }

    /** 手写 PBKDF2-HMAC-SHA256（Mac 的 doFinal 后自动 reset 回 init 状态）。 */
    static byte[] pbkdf2(String password, byte[] salt, int iterations, int keyLen) throws Exception {
        byte[] pw = password.getBytes(StandardCharsets.UTF_8);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(pw, "HmacSHA256"));

        int hLen = 32;
        int blocks = (keyLen + hLen - 1) / hLen;
        byte[] out = new byte[keyLen];

        for (int b = 0; b < blocks; b++) {
            byte[] block = new byte[salt.length + 4];
            System.arraycopy(salt, 0, block, 0, salt.length);
            int idx = b + 1;
            block[salt.length] = (byte) (idx >>> 24);
            block[salt.length + 1] = (byte) (idx >>> 16);
            block[salt.length + 2] = (byte) (idx >>> 8);
            block[salt.length + 3] = (byte) idx;

            byte[] u = mac.doFinal(block);
            byte[] t = u.clone();
            for (int i = 1; i < iterations; i++) {
                u = mac.doFinal(u);
                for (int k = 0; k < t.length; k++) t[k] ^= u[k];
            }
            System.arraycopy(t, 0, out, b * hLen, Math.min(hLen, keyLen - b * hLen));
        }
        return out;
    }

    private static String nowIso() {
        java.text.SimpleDateFormat f =
                new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date());
    }
}
