package local.f2a.totp;

import android.net.Uri;

/** 解析 otpauth://totp/Issuer:name?secret=...&issuer=...&digits=...&period=...&algorithm=... */
public class OtpAuthUri {
    public static Account parse(String s) {
        if (s == null || !s.startsWith("otpauth://")) return null;
        try {
            Uri u = Uri.parse(s);
            String path = u.getPath();
            String name = path == null ? "" : path.substring(1);
            String issuer = u.getQueryParameter("issuer");
            if (issuer == null) issuer = "";
            int colon = name.indexOf(':');
            if (colon >= 0) {
                String prefix = name.substring(0, colon).trim();
                if (issuer.isEmpty()) issuer = prefix;
                name = name.substring(colon + 1).trim();
            }
            String secret = u.getQueryParameter("secret");
            if (secret == null) return null;

            int digits = 6;
            String d = u.getQueryParameter("digits");
            if (d != null) try { digits = Integer.parseInt(d); } catch (Exception e) {}
            int period = 30;
            String p = u.getQueryParameter("period");
            if (p != null) try { period = Integer.parseInt(p); } catch (Exception e) {}
            String algo = u.getQueryParameter("algorithm");
            if (algo == null) algo = "SHA1";

            Account a = new Account();
            a.id = java.util.UUID.randomUUID().toString();
            a.issuer = issuer;
            a.name = name;
            a.secret = secret.replace(" ", "").toUpperCase();
            a.algorithm = algo.toUpperCase();
            a.digits = digits;
            a.period = period;
            return a;
        } catch (Exception e) {
            return null;
        }
    }
}
