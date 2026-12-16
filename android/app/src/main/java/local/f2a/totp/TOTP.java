package local.f2a.totp;

import java.io.ByteArrayOutputStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** RFC 6238 (TOTP) / RFC 4226 (HOTP)，只用 JDK 自带的 javax.crypto。 */
public final class TOTP {
    private TOTP() {}

    public static String generate(byte[] secret, long timeSeconds, int period, int digits, String algorithm) {
        long counter = timeSeconds / period;
        return hotp(secret, counter, digits, algorithm);
    }

    public static int secondsRemaining(long timeSeconds, int period) {
        long elapsed = timeSeconds % period;
        return (int) (period - elapsed);
    }

    public static String hotp(byte[] secret, long counter, int digits, String algorithm) {
        try {
            String alg = "HmacSHA1";
            if ("SHA256".equalsIgnoreCase(algorithm)) alg = "HmacSHA256";
            else if ("SHA512".equalsIgnoreCase(algorithm)) alg = "HmacSHA512";

            Mac mac = Mac.getInstance(alg);
            mac.init(new SecretKeySpec(secret, "RAW"));

            byte[] msg = new byte[8];
            long c = counter;
            for (int i = 7; i >= 0; i--) {
                msg[i] = (byte) (c & 0xff);
                c >>= 8;
            }
            byte[] hash = mac.doFinal(msg);

            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);

            int mod = 1;
            for (int i = 0; i < digits; i++) mod *= 10;
            String code = Integer.toString(binary % mod);
            while (code.length() < digits) code = "0" + code;
            return code;
        } catch (Exception e) {
            return "";
        }
    }

    /** RFC 4648 Base32 解码；非法输入返回 null。 */
    public static byte[] base32Decode(String input) {
        if (input == null) return null;
        final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        String s = input.toUpperCase().replace(" ", "").replace("-", "").replace("=", "");
        if (s.isEmpty()) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int bits = 0;
        int value = 0;
        for (int i = 0; i < s.length(); i++) {
            int idx = alphabet.indexOf(s.charAt(i));
            if (idx < 0) return null;
            value = (value << 5) | idx;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                out.write((value >> bits) & 0xff);
            }
        }
        return out.toByteArray();
    }

    /** 6 位码分两段：123 456 */
    public static String grouped(String code) {
        if (code != null && code.length() == 6) {
            return code.substring(0, 3) + " " + code.substring(3);
        }
        return code == null ? "" : code;
    }
}
