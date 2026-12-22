package com.renqin.libu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Persisted app state: gift ledgers, global standalone return-gift ledger, per-ledger page photos. */
public class AppStore {
    private static final String TAG = "AppStore";
    private static final String STATE_FILE = "state.json";
    private static final int STATE_VERSION = 4;
    private static final int STATUS_VERSION = 2; // every detail starts as 待确认 (yellow)
    private static final String PHOTO_TOKEN = "user";
    private static AppStore INSTANCE;

    public static class Ledger {
        public String id = "";
        public String docName = "";
        public LedgerData data = new LedgerData();
        public Map<String, Boolean> status = new HashMap<>();
    }

    /** One detail row together with the ledger it belongs to (used by 合计账本 mode). */
    public static class AggregateEntry {
        public String ledgerId = "";
        public String ledgerName = "";
        public Ledger ledger;
        public LedgerData.Detail detail;

        public AggregateEntry(String ledgerId, String ledgerName, Ledger ledger, LedgerData.Detail detail) {
            this.ledgerId = ledgerId == null ? "" : ledgerId;
            this.ledgerName = ledgerName == null ? "" : ledgerName;
            this.ledger = ledger;
            this.detail = detail;
        }
    }

    private final Context ctx;
    public List<Ledger> ledgers = new ArrayList<>();
    public String activeId = "";
    public LedgerData data = new LedgerData();
    public String docName = "";
    public Map<String, Boolean> status = new HashMap<>();
    /** Independent return-gift ledger shared by the whole app (never attached to gift ledgers). */
    public List<ReturnRecord> returns = new ArrayList<>();
    /** Privacy mode: hide all aggregate totals across the app (persisted). */
    public boolean privacyMode = false;
    /** 合计账本 mode: show all gift details from every ledger together (persisted). */
    public boolean aggregateMode = false;
    /** Whether the bundled demo ledger has already been seeded once (persisted). */
    private boolean demoSeeded = false;

    public static synchronized AppStore get(Context context) {
        if (INSTANCE == null) INSTANCE = new AppStore(context.getApplicationContext());
        return INSTANCE;
    }

    private AppStore(Context context) {
        this.ctx = context;
        boolean migrated = false;
        boolean loaded = false;
        File f = new File(ctx.getFilesDir(), STATE_FILE);
        if (f.exists()) {
            try {
                String s = readAll(new FileInputStream(f));
                JSONObject o = new JSONObject(s);
                privacyMode = o.optBoolean("privacyMode", false);
                aggregateMode = o.optBoolean("aggregateMode", false);
                demoSeeded = o.optBoolean("demoSeeded", false);
                boolean hasGlobalReturns = o.has("returns");
                JSONArray rarr = o.optJSONArray("returns");
                if (rarr != null) {
                    for (int i = 0; i < rarr.length(); i++) {
                        ReturnRecord r = ReturnRecord.fromJson(rarr.optJSONObject(i));
                        if (r == null) continue;
                        if (r.amount == null && (r.date == null || r.date.trim().isEmpty())) continue;
                        if (r.id == null || r.id.trim().isEmpty()) r.id = newReturnId();
                        returns.add(r);
                    }
                }
                if (o.has("ledgers")) {
                    int sv = o.optInt("statusVersion", 1);
                    JSONArray arr = o.optJSONArray("ledgers");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject lo = arr.getJSONObject(i);
                            Ledger l = readLedger(lo);
                            if (l != null) {
                                ledgers.add(l);
                                if (!hasGlobalReturns) migrateLegacyReturns(l, lo);
                            }
                        }
                    }
                    activeId = o.optString("activeId", "");
                    if (ledgers.isEmpty()) {
                        setActive(null);
                    } else {
                        Ledger active = findLedger(activeId);
                        if (active == null) active = ledgers.get(0);
                        setActive(active);
                    }
                    loaded = true;
                    if (sv < STATUS_VERSION) {
                        for (Ledger l : ledgers) resetPendingStatuses(l);
                        migrated = true;
                    } else {
                        for (Ledger l : ledgers) ensureStatuses(l);
                    }
                    if (data != null) data.recompute();
                    if (!hasGlobalReturns) migrated = true;
                } else if (o.has("data")) {
                    // Very old single-ledger state (v1): migrate into one ledger; gift statuses start pending.
                    LedgerData d = LedgerData.fromJson(o.getJSONObject("data").toString());
                    d.recompute();
                    Ledger l = new Ledger();
                    l.id = "ledger-" + System.currentTimeMillis();
                    l.docName = o.optString("docName", "我的账本");
                    l.data = d;
                    readBoolMap(o.optJSONObject("status"), l.status);
                    resetPendingStatuses(l);
                    ledgers.add(l);
                    setActive(l);
                    migrateLegacyReturns(l, o);
                    loaded = true;
                    migrated = true;
                }
            } catch (Exception e) {
                Log.w(TAG, "state load failed, starting empty", e);
                ledgers.clear();
                returns.clear();
                setActive(null);
                loaded = false;
            }
        }
        if (!loaded) {
            // New installs start empty in self-builds; 2.6.0 ships a deletable demo ledger.
            ledgers.clear();
            returns.clear();
            setActive(null);
            privacyMode = false;
            aggregateMode = false;
            if (BuildConfig.DEMO_LEDGER) {
                demoSeeded = true;
                seedDemo(true, true);
                migrated = true;
            }
        } else if (BuildConfig.DEMO_LEDGER && !demoSeeded) {
            // One-time upgrade: add the demo ledger without switching away from the user's ledger.
            // Only add demo returns when the user has no real return records yet.
            demoSeeded = true;
            seedDemo(false, returns.isEmpty());
            migrated = true;
        }
        if (data == null) data = new LedgerData();
        if (migrated) save();
    }

    private Ledger readLedger(JSONObject lo) throws Exception {
        Ledger l = new Ledger();
        l.id = lo.optString("id", "");
        if (l.id.isEmpty()) l.id = "ledger-" + System.currentTimeMillis() + "-" + ledgers.size();
        JSONObject dobj = lo.optJSONObject("data");
        l.data = dobj == null ? new LedgerData() : LedgerData.fromJson(dobj.toString());
        l.data.recompute();
        l.docName = lo.optString("docName", "我的账本");
        readBoolMap(lo.optJSONObject("status"), l.status);
        return l;
    }

    /** Moves old per-ledger/per-person return entries into the app-wide return ledger. */
    private void migrateLegacyReturns(Ledger l, JSONObject lo) {
        if (l == null || lo == null) return;
        Map<String, List<ReturnRecord>> rr = new HashMap<>();
        JSONObject obj = lo.optJSONObject("returnRecords");
        if (obj != null) {
            Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String detailId = it.next();
                JSONArray arr = obj.optJSONArray(detailId);
                if (arr == null) continue;
                List<ReturnRecord> list = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    ReturnRecord r = ReturnRecord.fromJson(arr.optJSONObject(i));
                    if (r == null) continue;
                    if (r.amount == null && (r.date == null || r.date.trim().isEmpty())) continue;
                    list.add(r);
                }
                if (!list.isEmpty()) rr.put(detailId, list);
            }
        }
        if (rr.isEmpty()) {
            Map<String, Double> amounts = new HashMap<>();
            Map<String, String> dates = new HashMap<>();
            readDoubleMap(lo.optJSONObject("returnAmounts"), amounts);
            JSONObject rd = lo.optJSONObject("returnDates");
            if (rd != null) {
                Iterator<String> it = rd.keys();
                while (it.hasNext()) { String k = it.next(); dates.put(k, rd.optString(k, "")); }
            }
            Set<String> keys = new HashSet<>();
            keys.addAll(amounts.keySet());
            keys.addAll(dates.keySet());
            for (String id : keys) {
                Double a = amounts.get(id);
                String dt = dates.get(id);
                if (a == null && (dt == null || dt.trim().isEmpty())) continue;
                List<ReturnRecord> list = new ArrayList<>();
                list.add(new ReturnRecord("", a, dt));
                rr.put(id, list);
            }
        }
        for (Map.Entry<String, List<ReturnRecord>> e : rr.entrySet()) {
            LedgerData.Detail d = l.data.findDetail(e.getKey());
            String name = d == null ? "" : d.name;
            for (ReturnRecord r : e.getValue()) {
                if (r == null) continue;
                if (r.amount == null && (r.date == null || r.date.trim().isEmpty())) continue;
                String key = (r.id == null ? "" : r.id) + "|" + name + "|" + r.amount + "|" + (r.date == null ? "" : r.date.trim());
                boolean dup = false;
                for (ReturnRecord ex : returns) {
                    String ek = (ex.id == null ? "" : ex.id) + "|" + ex.name + "|" + ex.amount + "|" + (ex.date == null ? "" : ex.date.trim());
                    // Legacy ids were generated per person, so also compare person + values.
                    if (ek.equals(key) || (ex.name.equals(name) && eq(ex.amount, r.amount)
                            && (ex.date == null ? "" : ex.date.trim()).equals(r.date == null ? "" : r.date.trim())
                            && r.id != null && !r.id.isEmpty() && looksLikeGlobalId(ex.id))) {
                        dup = true; break;
                    }
                }
                if (dup) continue;
                // Dedupe identical legacy rows copied across ledgers by name+amount+date.
                boolean same = false;
                for (ReturnRecord ex : returns) {
                    if (ex.name.equals(name) && eq(ex.amount, r.amount)
                            && (ex.date == null ? "" : ex.date.trim()).equals(r.date == null ? "" : r.date.trim())
                            && ex.id != null && ex.id.startsWith("legacy-")) { same = true; break; }
                }
                if (same) continue;
                ReturnRecord nr = new ReturnRecord();
                nr.id = "legacy-" + newReturnId().replace("legacy-", "");
                nr.name = name;
                nr.amount = r.amount;
                nr.date = r.date == null ? "" : r.date.trim();
                nr.note = r.note == null ? "" : r.note;
                returns.add(nr);
            }
        }
    }

    private static boolean looksLikeGlobalId(String id) { return id != null && id.startsWith("g"); }

    private static boolean eq(Double a, Double b) {
        if (a == null || b == null) return a == null && b == null;
        return Math.abs(a - b) < 0.0001;
    }

    private static String readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally { try { in.close(); } catch (Exception ignored) {} }
    }

    private static void readBoolMap(JSONObject o, Map<String, Boolean> out) {
        if (o == null) return;
        Iterator<String> it = o.keys();
        while (it.hasNext()) { String k = it.next(); out.put(k, o.optBoolean(k, false)); }
    }

    private static void readDoubleMap(JSONObject o, Map<String, Double> out) {
        if (o == null) return;
        Iterator<String> it = o.keys();
        while (it.hasNext()) { String k = it.next(); if (!o.isNull(k)) out.put(k, o.optDouble(k)); }
    }

    private void resetPendingStatuses(Ledger l) {
        if (l == null || l.data == null) return;
        l.status.clear();
        for (LedgerData.Detail d : l.data.details) l.status.put(d.id, false);
        for (LedgerData.PendingItem p : l.data.pending) {
            if ("page".equals(p.type)) l.status.put(p.id, false);
        }
    }

    private void ensureStatuses(Ledger l) {
        if (l == null || l.data == null) return;
        for (LedgerData.Detail d : l.data.details) {
            if (!l.status.containsKey(d.id)) l.status.put(d.id, false);
        }
        for (LedgerData.PendingItem p : l.data.pending) {
            if ("page".equals(p.type) && !l.status.containsKey(p.id)) l.status.put(p.id, false);
        }
    }

    private void setActive(Ledger l) {
        if (l == null) {
            activeId = "";
            docName = "";
            data = new LedgerData();
            status = new HashMap<>();
            return;
        }
        activeId = l.id;
        docName = l.docName;
        data = l.data;
        status = l.status;
    }

    private void syncActive() {
        Ledger l = findLedger(activeId);
        if (l == null) return;
        l.docName = docName == null ? "" : docName;
        if (data != null) l.data = data;
        if (status != null) l.status = status;
    }

    public Ledger findLedger(String id) {
        if (id == null) return null;
        for (Ledger l : ledgers) if (id.equals(l.id)) return l;
        return null;
    }

    public Ledger getActiveLedger() { return findLedger(activeId); }
    public List<Ledger> getLedgers() { return ledgers; }
    public boolean hasLedger() { return getActiveLedger() != null; }

    public synchronized void save() {
        try {
            syncActive();
            JSONObject o = new JSONObject();
            o.put("version", STATE_VERSION);
            o.put("statusVersion", STATUS_VERSION);
            o.put("privacyMode", privacyMode);
            o.put("aggregateMode", aggregateMode);
            o.put("demoSeeded", demoSeeded);
            o.put("activeId", activeId == null ? "" : activeId);
            JSONArray arr = new JSONArray();
            for (Ledger l : ledgers) arr.put(ledgerJson(l));
            o.put("ledgers", arr);
            JSONArray ra = new JSONArray();
            for (ReturnRecord r : returns) if (r != null) ra.put(r.toJson());
            o.put("returns", ra);
            File tmp = new File(ctx.getFilesDir(), STATE_FILE + ".tmp");
            File dst = new File(ctx.getFilesDir(), STATE_FILE);
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(o.toString().getBytes(StandardCharsets.UTF_8));
            fos.close();
            if (dst.exists()) dst.delete();
            tmp.renameTo(dst);
        } catch (Exception e) {
            Log.e(TAG, "save failed", e);
        }
    }

    private static JSONObject ledgerJson(Ledger l) throws Exception {
        JSONObject lo = new JSONObject();
        lo.put("id", l.id);
        lo.put("docName", l.docName == null ? "" : l.docName);
        lo.put("data", new JSONObject(l.data.toJson()));
        JSONObject st = new JSONObject();
        for (Map.Entry<String, Boolean> e : l.status.entrySet()) st.put(e.getKey(), e.getValue());
        lo.put("status", st);
        return lo;
    }

    // ---------- Gift ledger management ----------

    private String uniqueId(String prefix) {
        String base = prefix + System.currentTimeMillis();
        String id = base;
        int k = 2;
        while (findLedger(id) != null) { id = base + "-" + k; k++; }
        return id;
    }

    private String uniqueLedgerName(String base) {
        String b = base == null || base.trim().isEmpty() ? "我的账本" : base.trim();
        String candidate = b;
        int k = 2;
        while (true) {
            boolean exists = false;
            for (Ledger l : ledgers) if (candidate.equals(l.docName)) { exists = true; break; }
            if (!exists) return candidate;
            candidate = b + " " + k;
            k++;
        }
    }

    /** Creates an empty user-named gift ledger and switches to it. */
    public Ledger createLedger(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) n = "我的账本";
        Ledger l = new Ledger();
        l.id = uniqueId("ledger-");
        l.docName = uniqueLedgerName(n);
        l.data = new LedgerData();
        l.data.defaultDocName = l.docName;
        l.data.recompute();
        l.status = new HashMap<>();
        syncActive();
        ledgers.add(l);
        setActive(l);
        save();
        return l;
    }

    public boolean switchLedger(String id) {
        Ledger target = findLedger(id);
        if (target == null) return false;
        syncActive();
        setActive(target);
        ensureStatuses(target);
        target.data.recompute();
        save();
        return true;
    }

    public boolean renameLedger(String id, String name) {
        Ledger l = findLedger(id);
        String n = name == null ? "" : name.trim();
        if (l == null || n.isEmpty()) return false;
        l.docName = n;
        if (id.equals(activeId)) docName = n;
        save();
        return true;
    }

    public boolean deleteLedger(String id) {
        syncActive();
        Ledger target = findLedger(id);
        if (target == null) return false;
        boolean wasActive = id.equals(activeId);
        boolean wasDemo = target.id.startsWith("ledger-demo-");
        ledgers.remove(target);
        deletePhotoDir(target.id);
        if (wasDemo) removeDemoReturns();
        if (ledgers.isEmpty()) {
            setActive(null);
            aggregateMode = false;
        } else if (wasActive) {
            setActive(ledgers.get(0));
            ensureStatuses(ledgers.get(0));
        } else {
            syncActive();
        }
        save();
        return true;
    }

    private void removeDemoReturns() {
        Iterator<ReturnRecord> it = returns.iterator();
        while (it.hasNext()) {
            ReturnRecord r = it.next();
            if (r == null || r.id == null || !r.id.startsWith("demo-")) continue;
            File pf = returnPhotoFile(r.id);
            if (pf.exists()) pf.delete();
            it.remove();
        }
    }

    public int importXlsx(InputStream in, String fileName) throws Exception {
        XlsxIO.ImportResult ir = XlsxIO.read(in);
        Ledger l = new Ledger();
        l.id = uniqueId("ledger-");
        l.data = ir.data == null ? new LedgerData() : ir.data;
        l.data.recompute();
        l.status = new HashMap<>(ir.status);
        String n = fileName == null ? "" : fileName.trim();
        n = n.replaceAll("(?i)\\.xlsx?$", "");
        l.docName = uniqueLedgerName(n.isEmpty() ? "导入的账本" : n);
        l.data.defaultDocName = l.docName;
        ensureStatuses(l);
        syncActive();
        ledgers.add(l);
        setActive(l);
        // Old workbooks may contain a per-person return sheet; merge into the global return ledger.
        if (ir.legacyReturns != null) {
            for (ReturnRecord r : ir.legacyReturns) {
                if (r == null) continue;
                if (r.amount == null && (r.date == null || r.date.trim().isEmpty())) continue;
                boolean dup = false;
                for (ReturnRecord ex : returns) {
                    if (ex.name.equals(r.name) && eq(ex.amount, r.amount)
                            && (ex.date == null ? "" : ex.date).equals(r.date == null ? "" : r.date)) { dup = true; break; }
                }
                if (dup) continue;
                r.id = newReturnId();
                returns.add(r);
            }
        }
        save();
        return l.data.details.size();
    }

    public void exportXlsx(OutputStream out) throws Exception {
        XlsxIO.write(data, docName, status, out);
    }

    public void exportReturnsXlsx(OutputStream out) throws Exception {
        XlsxIO.writeReturns(returns, out);
    }

    // ---------- Confirmation status ----------

    public boolean isConfirmed(String id) {
        Boolean b = status.get(id);
        return b != null && b;
    }

    public void setConfirmed(String id, boolean confirmed) {
        status.put(id, confirmed);
        save();
    }

    /** Confirmation status of a detail row in a specific ledger (safe in 合计账本 mode). */
    public boolean isConfirmedIn(String ledgerId, String detailId) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.status == null || detailId == null) return false;
        Boolean b = l.status.get(detailId);
        return b != null && b;
    }

    public void setConfirmedIn(String ledgerId, String detailId, boolean confirmed) {
        Ledger l = findLedger(ledgerId);
        if (l == null || detailId == null) return;
        if (l.status == null) l.status = new HashMap<>();
        l.status.put(detailId, confirmed);
        if (l.id.equals(activeId)) status = l.status;
        save();
    }

    public void setAggregateMode(boolean on) {
        if (aggregateMode == on) return;
        aggregateMode = on;
        save();
    }

    /** All detail rows of all ledgers, in ledger order then record order. */
    public List<AggregateEntry> getAllDetailEntries() {
        List<AggregateEntry> out = new ArrayList<>();
        for (Ledger l : ledgers) {
            if (l == null || l.data == null) continue;
            for (LedgerData.Detail d : l.data.details) {
                if (d != null) out.add(new AggregateEntry(l.id, l.docName, l, d));
            }
        }
        return out;
    }

    /** Every ledger row whose person name equals the given name (trimmed). */
    public List<AggregateEntry> getDetailEntriesByName(String name) {
        String key = name == null ? "" : name.trim();
        List<AggregateEntry> out = new ArrayList<>();
        if (key.isEmpty()) return out;
        for (Ledger l : ledgers) {
            if (l == null || l.data == null) continue;
            for (LedgerData.Detail d : l.data.details) {
                if (d != null && d.name != null && d.name.trim().equals(key)) {
                    out.add(new AggregateEntry(l.id, l.docName, l, d));
                }
            }
        }
        return out;
    }

    /** Update one detail row in the ledger it belongs to. */
    public boolean updateDetailIn(String ledgerId, String id, String newName, Double newAmount, String newNote, String newIssue) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.data == null) return false;
        LedgerData dd = l.data;
        LedgerData.Detail d = dd.findDetail(id);
        if (d == null) return false;
        String nn = newName == null ? "" : newName.trim();
        if (nn.isEmpty()) return false;
        if (newAmount != null && (newAmount < 0 || newAmount > 100000000d)) return false;
        d.name = nn;
        d.surname = LedgerData.guessSurname(nn);
        d.amount = newAmount;
        d.note = newNote == null ? "" : newNote.trim();
        String is = newIssue == null ? "" : newIssue.trim();
        d.pendingIssue = is;
        if (!is.isEmpty()) {
            d.uncertain = is;
        } else if (d.uncertain != null && !d.uncertain.isEmpty()) {
            d.uncertain = "";
        }
        for (LedgerData.PendingItem p : dd.pending) {
            if ("detail".equals(p.type) && d.page.equals(p.page) && p.col != null && p.col == d.col) {
                p.name = d.name;
                p.amount = d.amount;
                p.origNote = d.note;
                p.issue = d.pendingIssue;
                p.photo = d.photo;
            }
        }
        dd.recompute();
        if (l.id.equals(activeId)) data = dd;
        save();
        return true;
    }

    private static String issueOf(LedgerData.Detail d) {
        if (d == null) return "";
        if (d.pendingIssue != null && !d.pendingIssue.trim().isEmpty()) return d.pendingIssue.trim();
        return d.uncertain == null ? "" : d.uncertain.trim();
    }

    public boolean renameDetail(String id, String newName) {
        if (data == null) return false;
        LedgerData.Detail d = data.findDetail(id);
        if (d == null) return false;
        return updateDetail(id, newName, d.amount, d.note, issueOf(d));
    }

    /** Update name, amount (nullable), note and pending-issue text; syncs surname/summary/pending. */
    public boolean updateDetail(String id, String newName, Double newAmount, String newNote, String newIssue) {
        if (data == null) return false;
        LedgerData.Detail d = data.findDetail(id);
        if (d == null) return false;
        String nn = newName == null ? "" : newName.trim();
        if (nn.isEmpty()) return false;
        if (newAmount != null && (newAmount < 0 || newAmount > 100000000d)) return false;
        d.name = nn;
        d.surname = LedgerData.guessSurname(nn);
        d.amount = newAmount;
        d.note = newNote == null ? "" : newNote.trim();
        String is = newIssue == null ? "" : newIssue.trim();
        d.pendingIssue = is;
        if (!is.isEmpty()) {
            d.uncertain = is;
        } else if (d.uncertain != null && !d.uncertain.isEmpty()) {
            d.uncertain = "";
        }
        for (LedgerData.PendingItem p : data.pending) {
            if ("detail".equals(p.type) && d.page.equals(p.page) && p.col != null && p.col == d.col) {
                p.name = d.name;
                p.amount = d.amount;
                p.origNote = d.note;
                p.issue = d.pendingIssue;
                p.photo = d.photo;
            }
        }
        data.recompute();
        save();
        return true;
    }

    /** Marks every detail and page-check item of a ledger confirmed/pending; only touches status. */
    public int setAllConfirmed(String ledgerId, boolean confirmed) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.data == null) return 0;
        ensureStatuses(l);
        int n = 0;
        for (LedgerData.Detail d : l.data.details) {
            l.status.put(d.id, confirmed);
            n++;
        }
        for (LedgerData.PendingItem p : l.data.pending) {
            if ("page".equals(p.type)) {
                l.status.put(p.id, confirmed);
                n++;
            }
        }
        save();
        return n;
    }

    public int confirmAll(String ledgerId) { return setAllConfirmed(ledgerId, true); }

    public int resetAllConfirmations(String ledgerId) { return setAllConfirmed(ledgerId, false); }

    public void setPrivacyMode(boolean on) {
        if (privacyMode == on) return;
        privacyMode = on;
        save();
    }

    public void setDocName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return;
        Ledger l = getActiveLedger();
        if (l == null) return;
        docName = n;
        l.docName = n;
        save();
    }

    // ---------- Bundled 2.6.0 demo data (deletable; disabled in self-build 1.6.8) ----------

    private static void addDemoInfo(LedgerData d, String k, String v) {
        LedgerData.InfoRow r = new LedgerData.InfoRow();
        r.a = k; r.b = v;
        d.infoRows.add(r);
    }

    private static void addDemoPage(LedgerData d, String page, String label, double subtotal,
                                    String[][] rows, int startSeq) {
        LedgerData.PageInfo pi = new LedgerData.PageInfo();
        pi.page = page;
        pi.photo = "demo";
        pi.manualSubtotal = subtotal;
        pi.footer = "示例账本 · " + label + "（演示）";
        pi.note = "示例页 · 共 " + rows.length + " 人 · 本页合计 " + demoMoney(subtotal);
        d.pages.add(pi);
        for (int i = 0; i < rows.length; i++) {
            LedgerData.Detail det = new LedgerData.Detail();
            det.page = page;
            det.col = i + 1;
            det.id = page + ":" + det.col;
            det.seq = startSeq + i + 1;
            det.name = rows[i][0];
            det.surname = LedgerData.guessSurname(det.name);
            det.amount = Double.parseDouble(rows[i][1]);
            det.note = rows[i][2];
            det.photo = "demo";
            d.details.add(det);
        }
    }

    private void seedDemo(boolean activate, boolean seedReturns) {
        Ledger l = new Ledger();
        l.id = uniqueId("ledger-demo-");
        l.docName = uniqueLedgerName("乔迁之喜 · 示例账本");
        l.data = new LedgerData();
        l.data.defaultDocName = l.docName;
        l.data.sourceTitle = "乔迁之喜 · 示例账本（演示数据）";
        addDemoInfo(l.data, "账本性质", "示例账本（演示数据），用于展示完整功能；可在「设置 → 切换账本」中直接删除。");
        addDemoInfo(l.data, "礼金合计", "12 人 · 2 页 · 合计 ¥100,000.00（全部为虚构演示数据）");
        addDemoInfo(l.data, "删除说明", "删除「示例账本」时会一并移除内置的示例回礼记录；真实账本数据不受影响。");

        String[][] p1 = {
                {"张三", "12000", "现金"},
                {"李四", "10000", "微信"},
                {"王五", "8888", "微信 + 红包"},
                {"赵六", "9999", "银行转账"},
                {"钱七", "8899", "现金"},
                {"孙八", "6666", "支付宝"}
        };
        String[][] p2 = {
                {"周九", "10000", "现金"},
                {"吴十", "8000", "微信"},
                {"郑小明", "7500", "微信"},
                {"王小红", "6200", "现金"},
                {"李建国", "5200", "微信"},
                {"张美丽", "6648", "现金"}
        };
        addDemoPage(l.data, "p01", "第 1 页", 56452, p1, 0);
        addDemoPage(l.data, "p02", "第 2 页", 43548, p2, p1.length);
        l.data.recompute();
        l.status = new HashMap<>();
        for (LedgerData.Detail d : l.data.details) l.status.put(d.id, false);
        // Show both confirmed (white) and pending (yellow) cards in the demo.
        l.status.put("p01:1", true);
        l.status.put("p01:2", true);
        ensureStatuses(l);

        syncActive();
        ledgers.add(l);
        if (activate || ledgers.size() == 1) setActive(l);
        writeDemoPagePhoto(l.id, "p01", "第 1 页", p1, 56452);
        writeDemoPagePhoto(l.id, "p02", "第 2 页", p2, 43548);
        if (seedReturns && returns.isEmpty()) seedDemoReturns();
    }

    private void seedDemoReturns() {
        Object[][] rows = {
                {"demo-g01", "张三", 800.0, "2026-12-18", "微信回礼，另附红包", false},
                {"demo-g02", "张三", 200.0, "2026-12-20", "现金补礼", false},
                {"demo-g03", "李四", 600.0, "2026-12-06", "现金", false},
                {"demo-g04", "王五", 500.0, "2026-11-28", "微信", false},
                {"demo-g05", "王五", 300.0, "2026-12-12", "代家人回礼", true},
                {"demo-g06", "赵六", 666.0, "2026-12-02", "微信", false},
                {"demo-g07", "钱七", 400.0, "2026-11-15", "现金", false},
                {"demo-g08", "孙八", 800.0, "2026-12-16", "支付宝", false},
                {"demo-g09", "周九", 1000.0, "2026-12-10", "现金，双份礼", false},
                {"demo-g10", "吴十", 500.0, "2026-11-20", "微信", false},
                {"demo-g11", "郑小明", 300.0, "2026-10-18", "现金", false},
                {"demo-g12", "王小红", 200.0, "2026-12-21", "代同事随礼", true}
        };
        for (Object[] row : rows) {
            ReturnRecord r = new ReturnRecord((String) row[0], (String) row[1], (Double) row[2],
                    (String) row[3], (String) row[4]);
            r.proxy = (Boolean) row[5];
            returns.add(r);
        }
        if (!returns.isEmpty()) writeDemoReturnPhoto(returns.get(0));
    }

    private void writeDemoPagePhoto(String ledgerId, String page, String label, String[][] rows, double subtotal) {
        int W = 900, H = 1200;
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(0xFFF7F0E2);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            p.setColor(0xFFD8C9B2);
            c.drawRect(26, 26, W - 26, H - 26, p);

            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFF3B2B1A);
            p.setTextSize(38);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("乔迁之喜 · 礼簿原页（示例）", W / 2f, 92, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(22);
            p.setColor(0xFF7C6B57);
            c.drawText(label + " · 演示图片，非真实礼簿", W / 2f, 138, p);

            int[] xs = {70, 160, 400, 680, 830};
            int top = 188, headH = 64, rowH = 108;
            p.setTextSize(26);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFF5A4430);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(xs[0], top, xs[4], top + headH, fillPaint(0xFFEFE3CF));
            String[] heads = {"列", "姓名", "礼金（元）", "备注"};
            for (int i = 0; i < heads.length; i++) {
                c.drawText(heads[i], (xs[i] + xs[i + 1]) / 2f, top + 43, p);
            }
            for (int i = 0; i < rows.length; i++) {
                int y = top + headH + i * rowH;
                if (i % 2 == 1) c.drawRect(xs[0], y, xs[4], y + rowH, fillPaint(0xFFFBF6EC));
                p.setTypeface(Typeface.DEFAULT);
                p.setColor(0xFF3B2B1A);
                p.setTextSize(24);
                c.drawText(String.valueOf(i + 1), (xs[0] + xs[1]) / 2f, y + 66, p);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextSize(28);
                c.drawText(rows[i][0], (xs[1] + xs[2]) / 2f, y + 68, p);
                p.setTextSize(26);
                c.drawText(demoMoney(Double.parseDouble(rows[i][1])), (xs[2] + xs[3]) / 2f, y + 67, p);
                p.setTypeface(Typeface.DEFAULT);
                p.setTextSize(22);
                p.setColor(0xFF6A5742);
                c.drawText(rows[i][2], (xs[3] + xs[4]) / 2f, y + 65, p);
            }
            int bottom = top + headH + rows.length * rowH;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setColor(0xFFCBBBA3);
            for (int x : xs) c.drawLine(x, top, x, bottom, p);
            for (int i = 0; i <= rows.length + 1; i++) {
                int y = top + (i == 0 ? 0 : headH + (i - 1) * rowH);
                c.drawLine(xs[0], y, xs[4], y, p);
            }

            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(31);
            p.setColor(0xFFA3453B);
            c.drawText("本页小计：" + demoMoney(subtotal), W / 2f, 990, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(22);
            p.setColor(0xFF7C6B57);
            c.drawText("示例账本 · " + label + " · 演示图片（非真实礼簿）", W / 2f, 1044, p);
            p.setTextSize(20);
            p.setColor(0xFFA0917E);
            c.drawText("可在「设置 → 切换账本」中直接删除示例账本", W / 2f, 1086, p);

            File f = photoFile(ledgerId, page);
            File dir = f.getParentFile();
            if (dir != null) dir.mkdirs();
            FileOutputStream fos = new FileOutputStream(f);
            try { bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos); } finally { fos.close(); }
        } catch (Exception e) {
            Log.w(TAG, "demo page photo failed", e);
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }

    private void writeDemoReturnPhoto(ReturnRecord r) {
        if (r == null) return;
        int W = 800, H = 600;
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(0xFFF3E3D3);
            Paint p = fillPaint(0xFFFFFBF6);
            c.drawRect(40, 40, W - 40, H - 40, p);
            p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(0xFFE0C7AE);
            c.drawRect(40, 40, W - 40, H - 40, p);

            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFF3B2B1A);
            p.setTextSize(34);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("回礼备注图片（示例）", W / 2f, 112, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(22);
            p.setColor(0xFF8A765F);
            c.drawText("App 自动生成的演示图片 · 仅保存在本机", W / 2f, 156, p);

            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(0xFF5A4430);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(27);
            c.drawText("姓名：" + r.name, 92, 242, p);
            c.drawText("日期：" + r.date, 92, 300, p);
            p.setColor(0xFFA3453B);
            p.setTextSize(32);
            c.drawText("回礼金额：" + demoMoney(r.amount == null ? 0 : r.amount), 92, 362, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(23);
            p.setColor(0xFF6A5742);
            c.drawText("备注：" + (r.note == null ? "" : r.note), 92, 428, p);
            p.setTextSize(20);
            p.setColor(0xFFA0917E);
            c.drawText("截图 / 照片类备注均可通过「添加图片」从图库选择", 92, 492, p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5);
            p.setColor(0xFFC74A3F);
            c.drawCircle(650, 430, 66, p);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(30);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("示例", 650, 441, p);

            File f = returnPhotoFile(r.id);
            File dir = f.getParentFile();
            if (dir != null) dir.mkdirs();
            FileOutputStream fos = new FileOutputStream(f);
            try { bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos); } finally { fos.close(); }
            r.photo = f.getName();
        } catch (Exception e) {
            Log.w(TAG, "demo return photo failed", e);
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }

    private static Paint fillPaint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private static String demoMoney(double v) {
        return String.format(java.util.Locale.ROOT, "¥%,.0f", v);
    }

    // ---------- Global standalone return-gift ledger ----------

    public ReturnRecord findReturnRecord(String id) {
        if (id == null) return null;
        for (ReturnRecord r : returns) if (r != null && id.equals(r.id)) return r;
        return null;
    }

    private String newReturnId() {
        long now = System.currentTimeMillis();
        int k = 0;
        Set<String> used = new HashSet<>();
        for (ReturnRecord r : returns) if (r != null && r.id != null) used.add(r.id);
        while (true) {
            String id = "g" + now + "-" + k;
            if (!used.contains(id)) return id;
            k++;
        }
    }

    public List<ReturnRecord> getReturnRecords() {
        return new ArrayList<>(returns);
    }

    /** Return records belonging to a person (matched by trimmed name), including 代登 records. */
    public List<ReturnRecord> getReturnRecordsByName(String name) {
        return getReturnRecordsByName(name, true);
    }

    public List<ReturnRecord> getReturnRecordsByName(String name, boolean includeProxy) {
        String key = name == null ? "" : name.trim();
        List<ReturnRecord> out = new ArrayList<>();
        if (key.isEmpty()) return out;
        for (ReturnRecord r : returns) {
            if (r == null || r.name == null) continue;
            if (!includeProxy && r.proxy) continue;
            if (r.name.trim().equals(key)) out.add(r);
        }
        return out;
    }

    /** Total of normal (non-代登) return records for a person. */
    public double returnTotalForName(String name) {
        double t = 0;
        for (ReturnRecord r : getReturnRecordsByName(name, false)) if (r.amount != null) t += r.amount;
        return LedgerData.round2(t);
    }

    /** Total of 代登 return records for a person. */
    public double returnProxyTotalForName(String name) {
        double t = 0;
        for (ReturnRecord r : getReturnRecordsByName(name)) if (r.proxy && r.amount != null) t += r.amount;
        return LedgerData.round2(t);
    }

    /** Number of normal (non-代登) return records. */
    public int returnRecordCount() {
        int n = 0;
        for (ReturnRecord r : returns) if (r != null && !r.proxy) n++;
        return n;
    }

    public int returnProxyRecordCount() {
        int n = 0;
        for (ReturnRecord r : returns) if (r != null && r.proxy) n++;
        return n;
    }

    /** 回礼总计：always excludes 代登 records. */
    public double returnTotal() {
        double t = 0;
        for (ReturnRecord r : returns) if (r != null && !r.proxy && r.amount != null) t += r.amount;
        return LedgerData.round2(t);
    }

    /** 代登总计：kept separate and never added to returnTotal(). */
    public double returnProxyTotal() {
        double t = 0;
        for (ReturnRecord r : returns) if (r != null && r.proxy && r.amount != null) t += r.amount;
        return LedgerData.round2(t);
    }

    /** Adds a return record and returns the created object (null when input is invalid). */
    public ReturnRecord addReturnRecordRecord(String name, double amount, String date, String note) {
        return addReturnRecordRecord(name, amount, date, note, false);
    }

    public ReturnRecord addReturnRecordRecord(String name, double amount, String date, String note, boolean proxy) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return null;
        if (amount < 0 || amount > 100000000d) return null;
        ReturnRecord r = new ReturnRecord(newReturnId(), n, LedgerData.round2(amount),
                date == null ? "" : date.trim(), note == null ? "" : note.trim());
        r.proxy = proxy;
        returns.add(r);
        save();
        return r;
    }

    public boolean addReturnRecord(String name, double amount, String date, String note) {
        return addReturnRecordRecord(name, amount, date, note) != null;
    }

    public boolean updateReturnRecord(String id, String name, double amount, String date, String note) {
        ReturnRecord r = findReturnRecord(id);
        return updateReturnRecord(id, name, amount, date, note, r != null && r.proxy);
    }

    public boolean updateReturnRecord(String id, String name, double amount, String date, String note, boolean proxy) {
        ReturnRecord r = findReturnRecord(id);
        if (r == null) return false;
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return false;
        if (amount < 0 || amount > 100000000d) return false;
        r.name = n;
        r.amount = LedgerData.round2(amount);
        r.date = date == null ? "" : date.trim();
        r.note = note == null ? "" : note.trim();
        r.proxy = proxy;
        save();
        return true;
    }

    public boolean deleteReturnRecord(String id) {
        for (int i = returns.size() - 1; i >= 0; i--) {
            ReturnRecord r = returns.get(i);
            if (r != null && id != null && id.equals(r.id)) {
                File pf = returnPhotoFile(id);
                if (pf.exists()) pf.delete();
                returns.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    // ---------- Local note photos for the standalone return-gift ledger ----------

    public File returnPhotoDir() {
        return new File(ctx.getFilesDir(), "return_photos");
    }

    public File returnPhotoFile(String returnId) {
        return new File(returnPhotoDir(), safeId(returnId) + ".jpg");
    }

    public boolean hasReturnPhoto(String returnId) {
        return returnId != null && !returnId.isEmpty() && returnPhotoFile(returnId).exists();
    }

    public boolean markReturnPhoto(String returnId) {
        ReturnRecord r = findReturnRecord(returnId);
        if (r == null) return false;
        r.photo = returnPhotoFile(returnId).getName();
        save();
        return true;
    }

    public boolean clearReturnPhoto(String returnId) {
        ReturnRecord r = findReturnRecord(returnId);
        File f = returnPhotoFile(returnId);
        if (f.exists()) f.delete();
        if (r != null) {
            r.photo = "";
            save();
            return true;
        }
        return false;
    }

    // ---------- Per-ledger page photos & recognized page rows ----------

    private static String safeId(String s) {
        if (s == null) return "ledger";
        return s.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public File photoDir(String ledgerId) {
        return new File(new File(ctx.getFilesDir(), "photos"), safeId(ledgerId));
    }

    public File photoFile(String ledgerId, String page) {
        return new File(photoDir(ledgerId), LedgerData.normalizePage(page) + ".jpg");
    }

    private void deletePhotoDir(String ledgerId) {
        deleteRec(photoDir(ledgerId));
    }

    private static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File c : kids) deleteRec(c);
        }
        f.delete();
    }

    public String nextPageForLedger(String ledgerId) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.data == null) return "p01";
        int max = 0;
        for (LedgerData.PageInfo p : l.data.pages) max = Math.max(max, LedgerData.pageNumber(p.page));
        for (LedgerData.Detail d : l.data.details) max = Math.max(max, LedgerData.pageNumber(d.page));
        return String.format(java.util.Locale.ROOT, "p%02d", max + 1);
    }

    /** Registers (or updates) the page photo binding for a ledger; photo file is saved by PhotoStore. */
    public boolean bindPagePhoto(String ledgerId, String page, String photoToken) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.data == null) return false;
        String pg = LedgerData.normalizePage(page);
        LedgerData.PageInfo pi = l.data.findPage(pg);
        if (pi == null) {
            pi = new LedgerData.PageInfo();
            pi.page = pg;
            l.data.pages.add(pi);
        }
        pi.photo = photoToken == null ? "" : photoToken;
        for (LedgerData.Detail d : l.data.details) if (pg.equals(d.page)) d.photo = pi.photo;
        for (LedgerData.PendingItem p : l.data.pending) if (pg.equals(p.page)) p.photo = pi.photo;
        l.data.recompute();
        ensureStatuses(l);
        save();
        return true;
    }

    /**
     * Saves recognized/manual rows for a page (photo already bound). Replaces any existing rows on that page.
     * Every row is bound to page pXX (and therefore to the page's photo) and starts 待确认.
     */
    public int setPageRows(String ledgerId, String page, List<LedgerData.Detail> rows) {
        Ledger l = findLedger(ledgerId);
        if (l == null || l.data == null) return 0;
        String pg = LedgerData.normalizePage(page);
        LedgerData.PageInfo existed = l.data.findPage(pg);
        String photo = existed == null ? "" : existed.photo;
        Iterator<LedgerData.Detail> dit = l.data.details.iterator();
        while (dit.hasNext()) {
            LedgerData.Detail d = dit.next();
            if (pg.equals(d.page)) dit.remove();
        }
        Iterator<LedgerData.PendingItem> pit = l.data.pending.iterator();
        while (pit.hasNext()) {
            LedgerData.PendingItem p = pit.next();
            if (pg.equals(p.page)) pit.remove();
        }
        Iterator<LedgerData.PageInfo> ppit = l.data.pages.iterator();
        while (ppit.hasNext()) {
            LedgerData.PageInfo p = ppit.next();
            if (pg.equals(p.page)) ppit.remove();
        }
        Set<Integer> usedCols = new HashSet<>();
        int nextCol = 1;
        int seq = 0;
        if (rows != null) {
            for (LedgerData.Detail src : rows) {
                if (src == null) continue;
                String nm = src.name == null ? "" : src.name.trim();
                if (nm.isEmpty() && src.amount == null && (src.note == null || src.note.trim().isEmpty())) continue;
                int col = src.col;
                if (col <= 0 || usedCols.contains(col)) {
                    while (usedCols.contains(nextCol)) nextCol++;
                    col = nextCol;
                }
                usedCols.add(col);
                LedgerData.Detail d = new LedgerData.Detail();
                d.page = pg;
                d.col = col;
                d.id = pg + ":" + col;
                d.seq = ++seq;
                d.name = nm.isEmpty() ? "未填姓名" : nm;
                d.surname = LedgerData.guessSurname(d.name);
                d.amount = src.amount;
                d.note = src.note == null ? "" : src.note.trim();
                d.uncertain = src.uncertain == null ? "" : src.uncertain.trim();
                d.pendingIssue = src.pendingIssue == null ? "" : src.pendingIssue.trim();
                if (d.pendingIssue.isEmpty()) d.pendingIssue = d.uncertain;
                d.photo = photo;
                l.data.details.add(d);
            }
        }
        LedgerData.PageInfo np = new LedgerData.PageInfo();
        np.page = pg;
        np.photo = photo;
        if (existed != null) {
            np.manualSubtotal = existed.manualSubtotal;
            np.footer = existed.footer;
            np.note = existed.note;
        }
        l.data.pages.add(np);
        l.data.recompute();
        ensureStatuses(l);
        save();
        return rows == null ? 0 : rows.size();
    }

    /** Legacy per-detail return helpers kept only for compilation of old callers; not used by v2.2 UI. */
    @Deprecated public List<ReturnRecord> getReturnRecords(String detailId) { return Collections.emptyList(); }
    @Deprecated public int getReturnRecordCount(String detailId) { return 0; }
    @Deprecated public Double getReturnAmount(String id) { return null; }
    @Deprecated public String getReturnDate(String id) { return null; }

    /** Opens a page photo stored in this ledger's private app folder. No bundled or cloud photos. */
    public InputStream openPhoto(String ledgerId, String page, String photo) {
        if (ledgerId == null || ledgerId.isEmpty() || page == null) return null;
        File f = photoFile(ledgerId, page);
        if (f.exists()) {
            try { return new FileInputStream(f); } catch (IOException ignored) {}
        }
        return null;
    }

    /** True only when the ledger's private page photo exists (imported locally by the user). */
    public boolean hasPhoto(String ledgerId, String page, String photo) {
        if (ledgerId == null || ledgerId.isEmpty() || page == null) return false;
        return photoFile(ledgerId, page).exists();
    }
}