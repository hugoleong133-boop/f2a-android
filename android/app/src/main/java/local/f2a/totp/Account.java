package local.f2a.totp;

import org.json.JSONObject;

/** 与 iOS 版 Account 的 JSON 字段一一对应（id/issuer/name/secret/algorithm/digits/period）。 */
public class Account {
    public String id;
    public String issuer = "";
    public String name = "";
    public String secret = "";
    public String algorithm = "SHA1";
    public int digits = 6;
    public int period = 30;

    public String label() {
        boolean noIssuer = issuer == null || issuer.isEmpty();
        boolean noName = name == null || name.isEmpty();
        if (noIssuer) return noName ? "" : name;
        if (noName) return issuer;
        return issuer + ": " + name;
    }

    public JSONObject toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("issuer", issuer == null ? "" : issuer);
        o.put("name", name == null ? "" : name);
        o.put("secret", secret);
        o.put("algorithm", algorithm == null ? "SHA1" : algorithm);
        o.put("digits", digits);
        o.put("period", period);
        return o;
    }

    public static Account fromJson(JSONObject o) {
        Account a = new Account();
        a.id = o.optString("id", "");
        if (a.id.isEmpty()) a.id = java.util.UUID.randomUUID().toString();
        a.issuer = o.optString("issuer", "");
        a.name = o.optString("name", "");
        a.secret = o.optString("secret", "");
        a.algorithm = o.optString("algorithm", "SHA1");
        a.digits = o.optInt("digits", 6);
        a.period = o.optInt("period", 30);
        return a;
    }
}
