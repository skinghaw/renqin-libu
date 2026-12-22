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
                {"阿","a"},{"爱","ai"},{"艾","ai"},{"安","an"},{"奥","ao"},{"敖","ao"},{"巴","ba"},{"柏","bai"},{"白","bai"},
                {"百里","baili"},{"班","ban"},{"邦","bang"},{"包","bao"},{"鲍","bao"},{"贝","bei"},{"毕","bi"},{"秘","bi"},{"闭","bi"},
                {"卞","bian"},{"边","bian"},{"宾","bin"},{"邴","bing"},{"薄","bo"},{"卜","bu"},{"步","bu"},{"蔡","cai"},{"曹","cao"},
                {"岑","cen"},{"柴","chai"},{"常","chang"},{"昌","chang"},{"巢","chao"},{"晁","chao"},{"车","che"},{"谌","chen"},
                {"陈","chen"},{"成","cheng"},{"承","cheng"},{"程","cheng"},{"池","chi"},{"迟","chi"},{"充","chong"},{"储","chu"},
                {"初","chu"},{"楚","chu"},{"褚","chu"},{"慈","ci"},{"次","ci"},{"丛","cong"},{"从","cong"},{"崔","cui"},{"代","dai"},
                {"戴","dai"},{"党","dang"},{"邓","deng"},{"狄","di"},{"邸","di"},{"典","dian"},{"刁","diao"},{"丁","ding"},
                {"东","dong"},{"董","dong"},{"东方","dongfang"},{"东郭","dongguo"},{"窦","dou"},{"豆","dou"},{"堵","du"},{"杜","du"},
                {"都","du"},{"段","duan"},{"段干","duangan"},{"端木","duanmu"},{"独孤","dugu"},{"鄂","e"},{"恩","en"},{"尔","er"},
                {"耳","er"},{"凡","fan"},{"樊","fan"},{"范","fan"},{"房","fang"},{"方","fang"},{"费","fei"},{"丰","feng"},
                {"冯","feng"},{"凤","feng"},{"封","feng"},{"逢","feng"},{"付","fu"},{"伏","fu"},{"傅","fu"},{"富","fu"},{"扶","fu"},
                {"符","fu"},{"干","gan"},{"甘","gan"},{"郜","gao"},{"高","gao"},{"盖","ge"},{"葛","ge"},{"耿","geng"},{"宫","gong"},
                {"巩","gong"},{"贡","gong"},{"龚","gong"},{"公良","gongliang"},{"公孙","gongsun"},{"公西","gongxi"},{"公羊","gongyang"},
                {"公冶","gongye"},{"苟","gou"},{"古","gu"},{"谷","gu"},{"顾","gu"},{"关","guan"},{"官","guan"},{"管","guan"},
                {"光","guang"},{"归","gui"},{"桂","gui"},{"谷梁","guliang"},{"国","guo"},{"过","guo"},{"郭","guo"},{"哈","ha"},
                {"海","hai"},{"韩","han"},{"杭","hang"},{"郝","hao"},{"何","he"},{"贺","he"},{"赫","he"},{"赫连","helian"},
                {"衡","heng"},{"宏","hong"},{"弘","hong"},{"洪","hong"},{"红","hong"},{"侯","hou"},{"后","hou"},{"胡","hu"},
                {"华","hua"},{"滑","hua"},{"花","hua"},{"怀","huai"},{"宦","huan"},{"皇","huang"},{"黄","huang"},{"皇甫","huangfu"},
                {"惠","hui"},{"霍","huo"},{"呼延","huyan"},{"冀","ji"},{"吉","ji"},{"姬","ji"},{"季","ji"},{"嵇","ji"},{"汲","ji"},
                {"籍","ji"},{"纪","ji"},{"蓟","ji"},{"计","ji"},{"贾","jia"},{"夹谷","jiagu"},{"简","jian"},{"姜","jiang"},
                {"江","jiang"},{"蒋","jiang"},{"焦","jiao"},{"揭","jie"},{"晋","jin"},{"金","jin"},{"靳","jin"},{"井","jing"},
                {"敬","jing"},{"景","jing"},{"荆","jing"},{"居","ju"},{"巨","ju"},{"鞠","ju"},{"阚","kan"},{"亢","kang"},{"康","kang"},
                {"柯","ke"},{"孔","kong"},{"寇","kou"},{"蒯","kuai"},{"况","kuang"},{"匡","kuang"},{"旷","kuang"},{"赖","lai"},
                {"兰","lan"},{"蓝","lan"},{"郎","lang"},{"劳","lao"},{"雷","lei"},{"冷","leng"},{"利","li"},{"厉","li"},{"李","li"},
                {"理","li"},{"郦","li"},{"黎","li"},{"廉","lian"},{"连","lian"},{"梁","liang"},{"廖","liao"},{"林","lin"},{"蔺","lin"},
                {"凌","ling"},{"令狐","linghu"},{"刘","liu"},{"柳","liu"},{"隆","long"},{"龙","long"},{"娄","lou"},{"卢","lu"},
                {"芦","lu"},{"路","lu"},{"逯","lu"},{"陆","lu"},{"鲁","lu"},{"鹿","lu"},{"栾","luan"},{"罗","luo"},{"骆","luo"},
                {"吕","lv"},{"律","lv"},{"闾丘","lvqiu"},{"马","ma"},{"麻","ma"},{"麦","mai"},{"满","man"},{"毛","mao"},{"茅","mao"},
                {"梅","mei"},{"门","men"},{"孟","meng"},{"蒙","meng"},{"宓","mi"},{"米","mi"},{"缪","miao"},{"苗","miao"},{"闵","min"},
                {"明","ming"},{"墨","mo"},{"莫","mo"},{"万俟","moqi"},{"牟","mou"},{"牧","mu"},{"穆","mu"},{"慕容","murong"},{"纳","na"},
                {"那","na"},{"南","nan"},{"南宫","nangong"},{"南门","nanmen"},{"能","neng"},{"倪","ni"},{"年","nian"},{"念","nian"},
                {"聂","nie"},{"宁","ning"},{"牛","niu"},{"钮","niu"},{"侬","nong"},{"农","nong"},{"偶","ou"},{"区","ou"},{"欧","ou"},
                {"欧阳","ouyang"},{"潘","pan"},{"盘","pan"},{"庞","pang"},{"裴","pei"},{"彭","peng"},{"皮","pi"},{"朴","piao"},
                {"平","ping"},{"繁","po"},{"普","pu"},{"浦","pu"},{"濮","pu"},{"蒲","pu"},{"濮阳","puyang"},{"亓","qi"},{"戚","qi"},
                {"祁","qi"},{"齐","qi"},{"钱","qian"},{"强","qiang"},{"乔","qiao"},{"漆雕","qidiao"},{"亓官","qiguan"},{"秦","qin"},
                {"覃","qin"},{"卿","qing"},{"清","qing"},{"青","qing"},{"丘","qiu"},{"仇","qiu"},{"秋","qiu"},{"裘","qiu"},
                {"邱","qiu"},{"屈","qu"},{"曲","qu"},{"渠","qu"},{"瞿","qu"},{"全","quan"},{"权","quan"},{"阙","que"},{"冉","ran"},
                {"壤驷","rangsi"},{"饶","rao"},{"任","ren"},{"容","rong"},{"戎","rong"},{"荣","rong"},{"融","rong"},{"汝","ru"},
                {"茹","ru"},{"阮","ruan"},{"芮","rui"},{"萨","sa"},{"赛","sai"},{"桑","sang"},{"沙","sha"},{"单","shan"},{"山","shan"},
                {"商","shang"},{"尚","shang"},{"上官","shangguan"},{"邵","shao"},{"韶","shao"},{"佘","she"},{"厍","she"},{"折","she"},
                {"慎","shen"},{"沈","shen"},{"申","shen"},{"盛","sheng"},{"申屠","shentu"},{"史","shi"},{"师","shi"},{"施","shi"},
                {"时","shi"},{"石","shi"},{"寿","shou"},{"束","shu"},{"舒","shu"},{"帅","shuai"},{"双","shuang"},{"水","shui"},
                {"税","shui"},{"司","si"},{"司空","sikong"},{"司寇","sikou"},{"司马","sima"},{"司徒","situ"},{"宋","song"},{"松","song"},
                {"宿","su"},{"粟","su"},{"苏","su"},{"眭","sui"},{"隋","sui"},{"随","sui"},{"孙","sun"},{"索","suo"},{"塔","ta"},
                {"台","tai"},{"太史","taishi"},{"太叔","taishu"},{"檀","tan"},{"谈","tan"},{"谭","tan"},{"唐","tang"},{"汤","tang"},
                {"澹台","tantai"},{"陶","tao"},{"滕","teng"},{"田","tian"},{"佟","tong"},{"同","tong"},{"童","tong"},{"通","tong"},
                {"屠","tu"},{"涂","tu"},{"庹","tuo"},{"拓跋","tuoba"},{"万","wan"},{"汪","wang"},{"王","wang"},{"卫","wei"},
                {"危","wei"},{"尉","wei"},{"隗","wei"},{"韦","wei"},{"魏","wei"},{"微生","weisheng"},{"文","wen"},{"温","wen"},
                {"闻","wen"},{"翁","weng"},{"闻人","wenren"},{"沃","wo"},{"乌","wu"},{"伍","wu"},{"吴","wu"},{"巫","wu"},{"武","wu"},
                {"毋","wu"},{"邬","wu"},{"巫马","wuma"},{"习","xi"},{"奚","xi"},{"席","xi"},{"西","xi"},{"郗","xi"},{"夏","xia"},
                {"夏侯","xiahou"},{"冼","xian"},{"鲜","xian"},{"向","xiang"},{"相","xiang"},{"项","xiang"},{"鲜于","xianyu"},
                {"肖","xiao"},{"萧","xiao"},{"解","xie"},{"谢","xie"},{"西门","ximen"},{"忻","xin"},{"辛","xin"},{"幸","xing"},
                {"邢","xing"},{"熊","xiong"},{"徐","xu"},{"许","xu"},{"须","xu"},{"顼","xu"},{"宣","xuan"},{"轩","xuan"},
                {"轩辕","xuanyuan"},{"薛","xue"},{"荀","xun"},{"郇","xun"},{"严","yan"},{"晏","yan"},{"燕","yan"},{"言","yan"},
                {"闫","yan"},{"阎","yan"},{"颜","yan"},{"杨","yang"},{"羊","yang"},{"阳","yang"},{"羊舌","yangshe"},{"姚","yao"},
                {"尧","yao"},{"冶","ye"},{"叶","ye"},{"伊","yi"},{"易","yi"},{"羿","yi"},{"衣","yi"},{"应","ying"},{"英","ying"},
                {"尤","you"},{"游","you"},{"于","yu"},{"余","yu"},{"俞","yu"},{"喻","yu"},{"宇","yu"},{"禹","yu"},{"蔚","yu"},
                {"虞","yu"},{"郁","yu"},{"鱼","yu"},{"元","yuan"},{"原","yuan"},{"苑","yuan"},{"袁","yuan"},{"尉迟","yuchi"},
                {"乐","yue"},{"岳","yue"},{"乐正","yuezheng"},{"云","yun"},{"员","yun"},{"恽","yun"},{"郧","yun"},{"宇文","yuwen"},
                {"宰父","zaifu"},{"昝","zan"},{"臧","zang"},{"曾","zeng"},{"扎","zha"},{"查","zha"},{"翟","zhai"},{"占","zhan"},
                {"展","zhan"},{"战","zhan"},{"湛","zhan"},{"詹","zhan"},{"仉","zhang"},{"张","zhang"},{"章","zhang"},
                {"长孙","zhangsun"},{"肇","zhao"},{"赵","zhao"},{"甄","zhen"},{"郑","zheng"},{"支","zhi"},{"仲","zhong"},
                {"钟","zhong"},{"钟离","zhongli"},{"仲孙","zhongsun"},{"周","zhou"},{"朱","zhu"},{"祝","zhu"},{"竹","zhu"},{"竺","zhu"},
                {"诸","zhu"},{"庄","zhuang"},{"颛孙","zhuansun"},{"诸葛","zhuge"},{"卓","zhuo"},{"子","zi"},{"訾","zi"},{"子车","ziche"},
                {"宗","zong"},{"宗政","zongzheng"},{"邹","zou"},{"祖","zu"},{"左","zuo"}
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
        if (py == null && surname.length() > 1) py = BUILTIN_PINYIN.get(surname.substring(0, 1));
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
