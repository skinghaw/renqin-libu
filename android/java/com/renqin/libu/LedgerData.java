package com.renqin.libu;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure-Java data model for the ledger. No Android dependencies (unit-testable on JVM). */
public class LedgerData {
    /** Common surnames' pinyin used when an imported workbook has no 拼音 column. */
    private static final Map<String, String> BUILTIN_PINYIN = new LinkedHashMap<>();
    static {
        String[][] pairs = {
                {"安","an"},{"敖","ao"},{"白","bai"},{"包","bao"},{"鲍","bao"},{"毕","bi"},{"卞","bian"},{"蔡","cai"},{"曹","cao"},{"岑","cen"},
                {"常","chang"},{"陈","chen"},{"程","cheng"},{"崔","cui"},{"戴","dai"},{"代","dai"},{"邓","deng"},{"丁","ding"},{"董","dong"},{"豆","dou"},
                {"杜","du"},{"段","duan"},{"樊","fan"},{"范","fan"},{"方","fang"},{"房","fang"},{"费","fei"},{"冯","feng"},{"符","fu"},{"付","fu"},
                {"傅","fu"},{"甘","gan"},{"高","gao"},{"葛","ge"},{"龚","gong"},{"古","gu"},{"顾","gu"},{"关","guan"},{"郭","guo"},{"韩","han"},
                {"何","he"},{"贺","he"},{"洪","hong"},{"侯","hou"},{"胡","hu"},{"黄","huang"},{"贾","jia"},{"江","jiang"},{"姜","jiang"},{"蒋","jiang"},
                {"金","jin"},{"康","kang"},{"柯","ke"},{"孔","kong"},{"赖","lai"},{"兰","lan"},{"雷","lei"},{"黎","li"},{"李","li"},{"梁","liang"},
                {"廖","liao"},{"林","lin"},{"刘","liu"},{"龙","long"},{"卢","lu"},{"陆","lu"},{"罗","luo"},{"吕","lv"},{"马","ma"},{"毛","mao"},
                {"梅","mei"},{"孟","meng"},{"米","mi"},{"莫","mo"},{"倪","ni"},{"聂","nie"},{"宁","ning"},{"潘","pan"},{"庞","pang"},{"彭","peng"},
                {"钱","qian"},{"秦","qin"},{"青","qing"},{"邱","qiu"},{"冉","ran"},{"任","ren"},{"邵","shao"},{"沈","shen"},{"石","shi"},{"宋","song"},
                {"苏","su"},{"孙","sun"},{"谭","tan"},{"汤","tang"},{"唐","tang"},{"陶","tao"},{"田","tian"},{"庹","tuo"},{"万","wan"},{"汪","wang"},
                {"王","wang"},{"韦","wei"},{"文","wen"},{"吴","wu"},{"伍","wu"},{"夏","xia"},{"向","xiang"},{"肖","xiao"},{"谢","xie"},{"徐","xu"},
                {"许","xu"},{"晏","yan"},{"艳","yan"},{"杨","yang"},{"姚","yao"},{"叶","ye"},{"易","yi"},{"余","yu"},{"袁","yuan"},{"张","zhang"},
                {"赵","zhao"},{"郑","zheng"},{"钟","zhong"},{"周","zhou"},{"朱","zhu"},{"邹","zou"},{"左","zuo"}
        };
        for (String[] p : pairs) BUILTIN_PINYIN.put(p[0], p[1]);
    }
    public String format = "renqin-ledger-v1";
    public String defaultDocName = "人亲账簿_礼金明细整理_修正版";
    public String sourceTitle = "人亲账簿 · 礼金明细（修正版）";
    public List<Detail> details = new ArrayList<>();
    public List<PageInfo> pages = new ArrayList<>();
    public List<SurnameStat> surnames = new ArrayList<>();
    public List<PendingItem> pending = new ArrayList<>();
    public List<InfoRow> infoRows = new ArrayList<>();
    public Map<String, String> pinyinHints = new LinkedHashMap<>();

    public static class Detail {
        public String id = "";
        public int seq;
        public String surname = "";
        public String name = "";
        public Double amount; // nullable (blank amount row)
        public String note = "";
        public String uncertain = "";
        public String pendingIssue = "";
        public String page = "";
        public int col;
        public String photo = "";

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("seq", seq); o.put("surname", surname); o.put("name", name);
            if (amount == null) o.put("amount", JSONObject.NULL); else o.put("amount", amount);
            o.put("note", note); o.put("uncertain", uncertain); o.put("pendingIssue", pendingIssue);
            o.put("page", page); o.put("col", col); o.put("photo", photo);
            return o;
        }

        static Detail fromJson(JSONObject o) {
            Detail d = new Detail();
            d.id = o.optString("id", "");
            d.seq = o.optInt("seq", 0);
            d.surname = o.optString("surname", "");
            d.name = o.optString("name", "");
            if (!o.isNull("amount") && o.has("amount")) d.amount = o.optDouble("amount");
            d.note = o.optString("note", "");
            d.uncertain = o.optString("uncertain", "");
            d.pendingIssue = o.optString("pendingIssue", d.uncertain);
            d.page = normalizePage(o.optString("page", "p01"));
            d.col = o.optInt("col", 0);
            d.photo = o.optString("photo", "");
            if (d.id.isEmpty()) d.id = d.page + ":" + d.col;
            if (d.pendingIssue == null) d.pendingIssue = "";
            return d;
        }
    }

    public static class PageInfo {
        public String page = "";
        public String photo = "";
        public Double manualSubtotal;
        public String footer = "";
        public String note = "";
        public int detailCount;
        public double detailTotal;
        public double diff;
        public int pendingCount;
        public String pageIssue = "";

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("page", page); o.put("photo", photo);
            if (manualSubtotal == null) o.put("manualSubtotal", JSONObject.NULL); else o.put("manualSubtotal", manualSubtotal);
            o.put("footer", footer); o.put("note", note); o.put("detailCount", detailCount);
            o.put("detailTotal", detailTotal); o.put("diff", diff); o.put("pendingCount", pendingCount);
            o.put("pageIssue", pageIssue);
            return o;
        }

        static PageInfo fromJson(JSONObject o) {
            PageInfo p = new PageInfo();
            p.page = normalizePage(o.optString("page", ""));
            p.photo = o.optString("photo", "");
            if (!o.isNull("manualSubtotal") && o.has("manualSubtotal")) p.manualSubtotal = o.optDouble("manualSubtotal");
            p.footer = o.optString("footer", "");
            p.note = o.optString("note", "");
            p.detailCount = o.optInt("detailCount", 0);
            p.detailTotal = o.optDouble("detailTotal", 0);
            p.diff = o.optDouble("diff", 0);
            p.pendingCount = o.optInt("pendingCount", 0);
            p.pageIssue = o.optString("pageIssue", "");
            return p;
        }
    }

    public static class SurnameStat {
        public String surname = "";
        public String pinyin = "";
        public int count;
        public double total;
        public double percent;
        public int pending;

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("surname", surname); o.put("pinyin", pinyin); o.put("count", count);
            o.put("total", total); o.put("percent", percent); o.put("pending", pending);
            return o;
        }

        static SurnameStat fromJson(JSONObject o) {
            SurnameStat s = new SurnameStat();
            s.surname = o.optString("surname", "");
            s.pinyin = o.optString("pinyin", "");
            s.count = o.optInt("count", 0);
            s.total = o.optDouble("total", 0);
            s.percent = o.optDouble("percent", 0);
            s.pending = o.optInt("pending", 0);
            return s;
        }
    }

    public static class PendingItem {
        public String id = "";
        public String type = "detail"; // detail | page
        public String page = "";
        public Integer col;
        public String name = "";
        public Double amount;
        public String issue = "";
        public String origNote = "";
        public String photo = "";

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("type", type); o.put("page", page);
            if (col == null) o.put("col", JSONObject.NULL); else o.put("col", col);
            o.put("name", name);
            if (amount == null) o.put("amount", JSONObject.NULL); else o.put("amount", amount);
            o.put("issue", issue); o.put("origNote", origNote); o.put("photo", photo);
            return o;
        }

        static PendingItem fromJson(JSONObject o) {
            PendingItem p = new PendingItem();
            p.id = o.optString("id", "");
            p.type = o.optString("type", "detail");
            p.page = normalizePage(o.optString("page", ""));
            if (!o.isNull("col") && o.has("col")) p.col = o.optInt("col");
            p.name = o.optString("name", "");
            if (!o.isNull("amount") && o.has("amount")) p.amount = o.optDouble("amount");
            p.issue = o.optString("issue", "");
            p.origNote = o.optString("origNote", "");
            p.photo = o.optString("photo", "");
            return p;
        }
    }

    public static class InfoRow {
        public String a = "", b = "";
        JSONObject toJson() throws Exception { JSONObject o = new JSONObject(); o.put("a", a); o.put("b", b); return o; }
        static InfoRow fromJson(JSONObject o) { InfoRow r = new InfoRow(); r.a = o.optString("a", ""); r.b = o.optString("b", ""); return r; }
    }

    public static String normalizePage(String raw) {
        if (raw == null) return "p01";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return "p01";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(s);
        if (m.find()) {
            try { return String.format(Locale.ROOT, "p%02d", Integer.parseInt(m.group(1))); } catch (Exception ignored) {}
        }
        return s;
    }

    public static int pageNumber(String page) {
        if (page == null) return 9999;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(page);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); } catch (Exception ignored) {}
        }
        return 9999;
    }

    public static String photoForPage(String page) {
        int n = pageNumber(page);
        if (n >= 1 && n <= 90) return String.valueOf(673 + n);
        return "";
    }

    public static String guessSurname(String name) {
        if (name == null) return "";
        String s = name.trim();
        if (s.isEmpty()) return "";
        String[] compound = {"欧阳","太史","端木","上官","司马","东方","独孤","南宫","万俟","闻人","夏侯","诸葛","尉迟","公羊","赫连","澹台","皇甫","宗政","濮阳","公冶","太叔","申屠","公孙","慕容","仲孙","钟离","长孙","宇文","司徒","鲜于","司空","闾丘","子车","亓官","司寇","巫马","公西","颛孙","壤驷","公良","漆雕","乐正","宰父","谷梁","拓跋","夹谷","轩辕","令狐","段干","百里","呼延","东郭","南门","羊舌","微生","公户","公玉","公仪","梁丘","公仲","公上","公门","公山","公坚","左丘","公伯","西门","公祖","第五","公乘","贯丘","公皙","南荣","东里","东宫","仲长","子书","子桑","即墨","达奚","褚师"};
        for (String c : compound) if (s.startsWith(c)) return c;
        return s.substring(0, s.offsetByCodePoints(0, 1));
    }

    public String pinyinOf(String surname) {
        if (surname == null) return "";
        String py = pinyinHints.get(surname);
        if (py != null && !py.trim().isEmpty()) return py.trim().toLowerCase(Locale.ROOT);
        py = BUILTIN_PINYIN.get(surname);
        return py == null ? "" : py;
    }

    public Detail findDetail(String id) {
        if (id == null) return null;
        for (Detail d : details) if (id.equals(d.id)) return d;
        return null;
    }

    public Detail findDetailByPageCol(String page, Integer col) {
        if (page == null || col == null) return null;
        for (Detail d : details) if (page.equals(d.page) && d.col == col) return d;
        return null;
    }

    public PageInfo findPage(String page) {
        for (PageInfo p : pages) if (p.page.equals(page)) return p;
        return null;
    }

    public double totalAmount() {
        double t = 0;
        for (Detail d : details) if (d.amount != null) t += d.amount;
        return t;
    }

    public int pendingDetailCount() {
        int n = 0;
        for (Detail d : details) if (d.uncertain != null && !d.uncertain.trim().isEmpty()) n++;
        return n;
    }

    public int surnameRank(String surname) {
        for (int i = 0; i < surnames.size(); i++) if (surnames.get(i).surname.equals(surname)) return i;
        return 9999;
    }

    public List<Detail> sortedBySurname() {
        List<Detail> list = new ArrayList<>(details);
        final Collator coll = Collator.getInstance(Locale.CHINA);
        Collections.sort(list, new Comparator<Detail>() {
            @Override public int compare(Detail a, Detail b) {
                int ra = surnameRank(a.surname), rb = surnameRank(b.surname);
                if (ra != rb) return Integer.compare(ra, rb);
                int c = coll.compare(a.name, b.name);
                if (c != 0) return c;
                int p = Integer.compare(pageNumber(a.page), pageNumber(b.page));
                return p != 0 ? p : Integer.compare(a.col, b.col);
            }
        });
        return list;
    }

    public List<Detail> sortedByPage() {
        List<Detail> list = new ArrayList<>(details);
        Collections.sort(list, new Comparator<Detail>() {
            @Override public int compare(Detail a, Detail b) {
                int p = Integer.compare(pageNumber(a.page), pageNumber(b.page));
                if (p != 0) return p;
                int c = Integer.compare(a.col, b.col);
                if (c != 0) return c;
                return Integer.compare(a.seq, b.seq);
            }
        });
        return list;
    }

    /** Recompute derived rows after import or rename. */
    public void recompute() {
        // normalize ids, pending issue linkage
        Map<String, Detail> byId = new HashMap<>();
        for (int i = 0; i < details.size(); i++) {
            Detail d = details.get(i);
            d.page = normalizePage(d.page);
            if (d.surname == null || d.surname.trim().isEmpty()) d.surname = guessSurname(d.name);
            if (d.id == null || d.id.isEmpty()) d.id = d.page + ":" + d.col;
            if (d.uncertain == null) d.uncertain = "";
            if (d.pendingIssue == null) d.pendingIssue = d.uncertain;
            if (d.note == null) d.note = "";
            if (d.photo == null) d.photo = "";
            byId.put(d.id, d);
        }
        Map<String, PendingItem> pendingDetail = new LinkedHashMap<>();
        for (PendingItem p : pending) {
            p.page = normalizePage(p.page);
            if ("detail".equals(p.type)) {
                String did = p.page + ":" + (p.col == null ? 0 : p.col);
                Detail d = byId.get(did);
                if (d != null) {
                    p.name = d.name;
                    p.amount = d.amount;
                    p.photo = d.photo;
                    if (p.issue == null || p.issue.trim().isEmpty()) p.issue = d.pendingIssue;
                    if (d.pendingIssue == null || d.pendingIssue.trim().isEmpty()) d.pendingIssue = p.issue;
                    pendingDetail.put(did, p);
                }
            } else {
                if (p.photo == null) p.photo = "";
            }
        }
        // Ensure every uncertain detail has a pending item
        for (Detail d : details) {
            boolean needs = (d.uncertain != null && !d.uncertain.trim().isEmpty()) || (d.pendingIssue != null && !d.pendingIssue.trim().isEmpty());
            if (needs && !pendingDetail.containsKey(d.id)) {
                PendingItem p = new PendingItem();
                p.id = "detail:" + d.page + ":" + d.col;
                p.type = "detail"; p.page = d.page; p.col = d.col; p.name = d.name;
                p.amount = d.amount; p.issue = d.pendingIssue.isEmpty() ? d.uncertain : d.pendingIssue;
                p.origNote = d.note; p.photo = d.photo;
                pending.add(p); pendingDetail.put(d.id, p);
            }
        }

        // Pages
        Map<String, List<Detail>> pageGroups = new LinkedHashMap<>();
        for (Detail d : details) {
            if (!pageGroups.containsKey(d.page)) pageGroups.put(d.page, new ArrayList<Detail>());
            pageGroups.get(d.page).add(d);
        }
        Map<String, PageInfo> pageMap = new LinkedHashMap<>();
        for (PageInfo p : pages) {
            p.page = normalizePage(p.page);
            if (p.photo == null) p.photo = "";
            pageMap.put(p.page, p);
        }
        for (String pg : pageGroups.keySet()) {
            if (!pageMap.containsKey(pg)) {
                PageInfo np = new PageInfo(); np.page = pg; np.photo = ""; pageMap.put(pg, np);
            }
        }
        for (PageInfo p : pageMap.values()) {
            List<Detail> rows = pageGroups.get(p.page);
            p.detailCount = rows == null ? 0 : rows.size();
            double total = 0; int pendingCnt = 0;
            if (rows != null) for (Detail d : rows) {
                if (d.amount != null) total += d.amount;
                if (d.uncertain != null && !d.uncertain.trim().isEmpty()) pendingCnt++;
            }
            p.detailTotal = round2(total);
            p.pendingCount = pendingCnt;
            p.diff = p.manualSubtotal == null ? 0 : round2(p.detailTotal - p.manualSubtotal);
            StringBuilder sb = new StringBuilder();
            for (PendingItem it : pending) {
                if ("page".equals(it.type) && p.page.equals(it.page) && it.issue != null && !it.issue.trim().isEmpty()) {
                    if (sb.length() > 0) sb.append("；");
                    sb.append(it.issue.trim());
                }
            }
            p.pageIssue = sb.toString();
        }
        pages = new ArrayList<>(pageMap.values());
        Collections.sort(pages, new Comparator<PageInfo>() {
            @Override public int compare(PageInfo a, PageInfo b) { return Integer.compare(pageNumber(a.page), pageNumber(b.page)); }
        });

        // Surnames
        for (SurnameStat s : surnames) if (s.pinyin != null && !s.pinyin.trim().isEmpty()) pinyinHints.put(s.surname, s.pinyin.trim());
        final Map<String, String> hints = pinyinHints;
        final Collator coll = Collator.getInstance(Locale.CHINA);
        Map<String, List<Detail>> sgroups = new LinkedHashMap<>();
        for (Detail d : details) {
            if (!sgroups.containsKey(d.surname)) sgroups.put(d.surname, new ArrayList<Detail>());
            sgroups.get(d.surname).add(d);
        }
        double grand = totalAmount();
        List<SurnameStat> stats = new ArrayList<>();
        for (Map.Entry<String, List<Detail>> e : sgroups.entrySet()) {
            SurnameStat st = new SurnameStat();
            st.surname = e.getKey();
            st.pinyin = pinyinOf(st.surname);
            st.count = e.getValue().size();
            double sum = 0; int pend = 0;
            for (Detail d : e.getValue()) {
                if (d.amount != null) sum += d.amount;
                if (d.uncertain != null && !d.uncertain.trim().isEmpty()) pend++;
            }
            st.total = round2(sum);
            st.pending = pend;
            st.percent = grand == 0 ? 0 : st.total / grand;
            stats.add(st);
        }
        Collections.sort(stats, new Comparator<SurnameStat>() {
            @Override public int compare(SurnameStat a, SurnameStat b) {
                boolean ka = a.pinyin != null && !a.pinyin.isEmpty();
                boolean kb = b.pinyin != null && !b.pinyin.isEmpty();
                if (ka && kb) {
                    int c = a.pinyin.compareToIgnoreCase(b.pinyin);
                    return c != 0 ? c : coll.compare(a.surname, b.surname);
                }
                if (ka != kb) return ka ? -1 : 1;
                int c = coll.compare(a.surname, b.surname);
                return c != 0 ? c : a.surname.compareTo(b.surname);
            }
        });
        surnames = stats;
    }

    public static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    public String toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("format", format); o.put("defaultDocName", defaultDocName); o.put("sourceTitle", sourceTitle);
        JSONArray da = new JSONArray(); for (Detail d : details) da.put(d.toJson()); o.put("details", da);
        JSONArray pa = new JSONArray(); for (PageInfo p : pages) pa.put(p.toJson()); o.put("pages", pa);
        JSONArray sa = new JSONArray(); for (SurnameStat s : surnames) sa.put(s.toJson()); o.put("surnames", sa);
        JSONArray pna = new JSONArray(); for (PendingItem p : pending) pna.put(p.toJson()); o.put("pending", pna);
        JSONArray ia = new JSONArray(); for (InfoRow r : infoRows) ia.put(r.toJson()); o.put("infoRows", ia);
        JSONObject hints = new JSONObject(); for (Map.Entry<String, String> e : pinyinHints.entrySet()) hints.put(e.getKey(), e.getValue());
        o.put("pinyinHints", hints);
        return o.toString();
    }

    public static LedgerData fromJson(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        LedgerData d = new LedgerData();
        d.format = o.optString("format", d.format);
        d.defaultDocName = o.optString("defaultDocName", d.defaultDocName);
        d.sourceTitle = o.optString("sourceTitle", d.sourceTitle);
        JSONArray da = o.optJSONArray("details");
        if (da != null) for (int i = 0; i < da.length(); i++) d.details.add(Detail.fromJson(da.getJSONObject(i)));
        JSONArray pa = o.optJSONArray("pages");
        if (pa != null) for (int i = 0; i < pa.length(); i++) d.pages.add(PageInfo.fromJson(pa.getJSONObject(i)));
        JSONArray sa = o.optJSONArray("surnames");
        if (sa != null) for (int i = 0; i < sa.length(); i++) {
            SurnameStat s = SurnameStat.fromJson(sa.getJSONObject(i));
            d.surnames.add(s);
            if (!s.pinyin.isEmpty()) d.pinyinHints.put(s.surname, s.pinyin);
        }
        JSONArray pna = o.optJSONArray("pending");
        if (pna != null) for (int i = 0; i < pna.length(); i++) d.pending.add(PendingItem.fromJson(pna.getJSONObject(i)));
        JSONArray ia = o.optJSONArray("infoRows");
        if (ia != null) for (int i = 0; i < ia.length(); i++) {
            Object item = ia.get(i);
            if (item instanceof JSONArray) {
                JSONArray pair = (JSONArray) item;
                InfoRow ir = new InfoRow();
                ir.a = pair.optString(0, ""); ir.b = pair.optString(1, "");
                d.infoRows.add(ir);
            } else if (item instanceof JSONObject) {
                d.infoRows.add(InfoRow.fromJson((JSONObject) item));
            }
        }
        JSONObject hints = o.optJSONObject("pinyinHints");
        if (hints != null) {
            java.util.Iterator<String> it = hints.keys();
            while (it.hasNext()) { String k = it.next(); d.pinyinHints.put(k, hints.optString(k, "")); }
        }
        return d;
    }
}
