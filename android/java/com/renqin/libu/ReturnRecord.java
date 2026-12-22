package com.renqin.libu;

import org.json.JSONObject;

/** One entry in the standalone return-gift ledger (not tied to any gift ledger). */
public class ReturnRecord {
    public String id = "";
    public String name = "";
    public Double amount;
    public String date = "";
    public String note = "";
    public String photo = ""; // local filename under files/return_photos (empty = no note photo)
    public boolean proxy = false; // 代登: marked separately and excluded from return totals

    public ReturnRecord() {}

    public ReturnRecord(String id, String name, Double amount, String date, String note) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name.trim();
        this.amount = amount;
        this.date = date == null ? "" : date.trim();
        this.note = note == null ? "" : note.trim();
        this.photo = "";
    }

    public ReturnRecord(String id, Double amount, String date) {
        this(id, "", amount, date, "");
    }

    public JSONObject toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id == null ? "" : id);
        o.put("name", name == null ? "" : name);
        if (amount == null) o.put("amount", JSONObject.NULL); else o.put("amount", amount);
        o.put("date", date == null ? "" : date);
        o.put("note", note == null ? "" : note);
        o.put("photo", photo == null ? "" : photo);
        o.put("proxy", proxy);
        return o;
    }

    public static ReturnRecord fromJson(JSONObject o) {
        if (o == null) return null;
        ReturnRecord r = new ReturnRecord();
        r.id = o.optString("id", "");
        r.name = o.optString("name", "");
        r.amount = o.has("amount") && !o.isNull("amount") ? o.optDouble("amount") : null;
        r.date = o.optString("date", "");
        r.note = o.optString("note", "");
        r.photo = o.optString("photo", "");
        r.proxy = o.optBoolean("proxy", false);
        return r;
    }
}